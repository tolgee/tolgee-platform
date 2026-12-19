package io.tolgee.ee.service.document

import io.tolgee.batch.FailedDontRequeueException
import io.tolgee.batch.data.BatchJobDto
import io.tolgee.constants.Feature
import io.tolgee.constants.Message
import io.tolgee.constants.MtServiceType
import io.tolgee.dtos.LlmParams
import io.tolgee.dtos.cacheable.LanguageDto
import io.tolgee.dtos.cacheable.ProjectDto
import io.tolgee.ee.service.LlmProviderResolver
import io.tolgee.ee.service.LlmProviderService
import io.tolgee.ee.service.document.DocumentAiTranslationPrompt.ContextParagraph
import io.tolgee.ee.service.document.DocumentAiTranslationPrompt.Item
import io.tolgee.ee.service.glossary.GlossaryTermService
import io.tolgee.ee.service.prompt.PromptServiceEeImpl
import io.tolgee.exceptions.LlmProviderMaxTokensExceededException
import io.tolgee.model.batch.params.DocumentAiTranslationJobParams
import io.tolgee.model.enums.LlmProviderPriority
import io.tolgee.model.enums.TranslationState
import io.tolgee.model.translation.Translation
import io.tolgee.repository.document.DocumentRepository
import io.tolgee.repository.document.DocumentSegmentRepository
import io.tolgee.service.LlmPropertiesService
import io.tolgee.service.document.DocumentAiTranslationService
import io.tolgee.service.language.LanguageService
import io.tolgee.service.project.ProjectFeatureGuard
import io.tolgee.service.project.ProjectService
import io.tolgee.service.translation.TranslationService
import kotlinx.coroutines.ensureActive
import org.springframework.context.annotation.Primary
import org.springframework.stereotype.Service
import tools.jackson.databind.ObjectMapper
import kotlin.coroutines.CoroutineContext

@Primary
@Service
class DocumentAiTranslationServiceEeImpl(
  private val documentRepository: DocumentRepository,
  private val documentSegmentRepository: DocumentSegmentRepository,
  private val projectService: ProjectService,
  private val languageService: LanguageService,
  private val translationService: TranslationService,
  private val promptService: PromptServiceEeImpl,
  private val glossaryTermService: GlossaryTermService,
  private val projectFeatureGuard: ProjectFeatureGuard,
  private val objectMapper: ObjectMapper,
  private val llmProviderService: LlmProviderService,
  private val llmProviderResolver: LlmProviderResolver,
) : DocumentAiTranslationService {
  private class Request(
    val project: ProjectDto,
    val documentName: String,
    val maxSourceChars: Int,
    val source: LanguageDto,
    val target: LanguageDto,
    val before: List<ContextParagraph>,
    val after: List<ContextParagraph>,
    val coroutineContext: CoroutineContext,
  )

  override fun translateChunk(
    job: BatchJobDto,
    keyIds: List<Long>,
    coroutineContext: CoroutineContext,
  ): Set<Long> {
    val params = objectMapper.convertValue(job.params, DocumentAiTranslationJobParams::class.java)
    val project = projectService.getDto(job.projectId ?: return emptySet())
    if (!projectFeatureGuard.isFeatureEnabled(Feature.DOCUMENT_TRANSLATION, project)) {
      throw FailedDontRequeueException(Message.FEATURE_NOT_ENABLED, listOf(), IllegalStateException())
    }
    val document = documentRepository.findByProjectIdAndId(project.id, params.documentId) ?: return emptySet()
    val orderedKeyIds = documentSegmentRepository.findAllByDocumentIdOrderByPosition(document.id).map { it.key.id }
    val chunkKeyIds = orderedKeyIds.filter { it in keyIds.toSet() }
    val (beforeIds, afterIds) = DocumentAiTranslationPrompt.contextAround(orderedKeyIds, chunkKeyIds)

    val languages = languageService.getProjectLanguages(project.id)
    val source = languages.first { it.base }
    val targets = languages.filter { it.id in params.targetLanguageIds && !it.base }
    val translations =
      translationService
        .getForKeys(chunkKeyIds + beforeIds + afterIds, (targets + source).map { it.tag })
        .associateBy { it.key.id to it.language.id }

    fun text(
      keyId: Long,
      language: LanguageDto,
    ) = translations[keyId to language.id]?.text?.takeIf { it.isNotBlank() }

    fun context(
      ids: List<Long>,
      target: LanguageDto,
    ) = ids.mapNotNull { id -> text(id, source)?.let { ContextParagraph(it, text(id, target)) } }

    val invalid = mutableSetOf<Long>()
    targets.forEach { target ->
      val toTranslate =
        chunkKeyIds.filter { keyId ->
          val existing = translations[keyId to target.id]
          text(keyId, source) != null &&
            existing?.state != TranslationState.REVIEWED &&
            (params.overwriteExisting || existing?.text.isNullOrBlank())
        }
      if (toTranslate.isEmpty()) return@forEach
      val items = toTranslate.mapIndexed { index, keyId -> Item("${index + 1}", text(keyId, source)!!) }
      val request =
        Request(
          project,
          document.name,
          maxSourceChars(project),
          source,
          target,
          context(beforeIds, target),
          context(afterIds, target),
          coroutineContext,
        )
      val results = translate(request, items)
      items.forEachIndexed { index, item ->
        val keyId = toTranslate[index]
        val result = results[item.id]
        if (result == null) {
          invalid += keyId
          return@forEachIndexed
        }
        save(translations[keyId to target.id] ?: translationService.getOrCreate(project.id, keyId, target.id), result)
      }
    }
    return invalid
  }

  private fun maxSourceChars(project: ProjectDto): Int {
    val organizationId = project.organizationOwnerId
    val name = llmProviderResolver.resolveProviderName(organizationId, LlmPropertiesService.DEFAULT_PROVIDER_ALIAS)
    val provider = llmProviderService.getProviderByName(organizationId, name, LlmProviderPriority.LOW)
    return DocumentAiTranslationPrompt.maxSourceChars(provider.maxTokens)
  }

  private fun save(
    translation: Translation,
    text: String,
  ) {
    translation.resetFlags()
    translation.state = TranslationState.TRANSLATED
    translation.auto = true
    translation.mtProvider = MtServiceType.PROMPT
    translation.text = text
    translationService.save(translation)
  }

  /** Valid translations by item id; an item with a missing or invalid translation is retried once alone with the other failed ones. */
  private fun translate(
    request: Request,
    items: List<Item>,
  ): Map<String, String> =
    DocumentAiTranslationPrompt
      .split(items)
      .flatMap { batch ->
        val first = call(request, batch)
        val retry = batch.filter { it.id !in first }
        if (retry.isEmpty()) return@flatMap first.entries
        first.entries + call(request, retry).entries
      }.associate { it.key to it.value }

  private fun call(
    request: Request,
    items: List<Item>,
  ): Map<String, String> {
    request.coroutineContext.ensureActive()
    val prompt =
      DocumentAiTranslationPrompt.render(
        DocumentAiTranslationPrompt.Input(
          documentName = request.documentName,
          sourceLanguage = "${request.source.name} (${request.source.tag})",
          targetLanguage = "${request.target.name} (${request.target.tag})",
          projectDescription = request.project.aiTranslatorPromptDescription,
          languageNote = request.target.aiTranslatorPromptDescription,
          glossary = glossary(request, items),
          before = request.before,
          after = request.after,
          items = items,
        ),
        objectMapper,
      )
    val params =
      LlmParams(
        messages = listOf(LlmParams.Companion.LlmMessage(LlmParams.Companion.LlmMessageType.TEXT, prompt)),
        shouldOutputJson = true,
        priority = LlmProviderPriority.LOW,
        responseSchema = DocumentAiTranslationPrompt.SCHEMA,
      )
    val response =
      try {
        // shortcut: always the default LLM provider, documents have no prompt customization yet;
        // read the provider from the project's MT settings when they get one
        promptService.callProviderAndChargeCredits(
          request.project.organizationOwnerId,
          params,
          LlmPropertiesService.DEFAULT_PROVIDER_ALIAS,
        )
      } catch (e: LlmProviderMaxTokensExceededException) {
        if (items.size == 1) throw e
        return items
          .chunked(
            (items.size + 1) / 2,
          ).flatMap { call(request, it).entries }
          .associate { it.key to it.value }
      }
    val sources = items.associate { it.id to it.text }
    return DocumentAiTranslationPrompt
      .parse(response.response, sources.keys, objectMapper)
      .filter { (id, text) -> DocumentAiTranslationPrompt.isValid(sources.getValue(id), text) }
  }

  private fun glossary(
    request: Request,
    items: List<Item>,
  ): List<Map<String, Any?>> =
    glossaryTermService
      .getGlossaryTerms(request.project, request.source.tag, request.target.tag, items.joinToString("\n") { it.text })
      .map { term ->
        mapOf(
          "source" to term.source,
          "target" to term.target?.takeIf { it.isNotBlank() },
          "description" to term.description?.takeIf { it.isNotBlank() },
          "isNonTranslatable" to term.isNonTranslatable?.takeIf { it },
          "isCaseSensitive" to term.isCaseSensitive?.takeIf { it },
          "isAbbreviation" to term.isAbbreviation?.takeIf { it },
          "isForbiddenTerm" to term.isForbiddenTerm?.takeIf { it },
        ).filterValues { it != null }
      }
}
