package io.tolgee.ee.service.document

import io.tolgee.batch.BatchJobService
import io.tolgee.batch.FailedDontRequeueException
import io.tolgee.batch.data.BatchJobDto
import io.tolgee.batch.data.BatchJobType
import io.tolgee.batch.request.DocumentAiTranslationRequest
import io.tolgee.component.LockingProvider
import io.tolgee.constants.Feature
import io.tolgee.constants.Message
import io.tolgee.constants.MtServiceType
import io.tolgee.dtos.LlmParams
import io.tolgee.dtos.cacheable.LanguageDto
import io.tolgee.dtos.cacheable.ProjectDto
import io.tolgee.ee.data.document.DocumentAiTranslateRequest
import io.tolgee.ee.data.document.DocumentSettings
import io.tolgee.ee.service.LlmProviderResolver
import io.tolgee.ee.service.LlmProviderService
import io.tolgee.ee.service.document.DocumentAiTranslationPrompt.ContextParagraph
import io.tolgee.ee.service.document.DocumentAiTranslationPrompt.Item
import io.tolgee.ee.service.glossary.GlossaryTermService
import io.tolgee.ee.service.prompt.PromptServiceEeImpl
import io.tolgee.exceptions.BadRequestException
import io.tolgee.exceptions.LlmProviderMaxTokensExceededException
import io.tolgee.exceptions.NotFoundException
import io.tolgee.model.Project
import io.tolgee.model.batch.BatchJob
import io.tolgee.model.batch.params.DocumentAiTranslationJobParams
import io.tolgee.model.enums.LlmProviderPriority
import io.tolgee.model.enums.TranslationState
import io.tolgee.model.translation.Translation
import io.tolgee.repository.document.DocumentRepository
import io.tolgee.security.authentication.AuthenticationFacade
import io.tolgee.service.LlmPropertiesService
import io.tolgee.service.document.DocumentAiTranslationService
import io.tolgee.service.language.LanguageService
import io.tolgee.service.project.ProjectFeatureGuard
import io.tolgee.service.project.ProjectService
import io.tolgee.service.security.SecurityService
import io.tolgee.service.translation.TranslationService
import io.tolgee.util.Logging
import io.tolgee.util.executeInNewTransaction
import io.tolgee.util.logger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ensureActive
import org.springframework.context.annotation.Primary
import org.springframework.stereotype.Service
import org.springframework.transaction.PlatformTransactionManager
import org.springframework.transaction.annotation.Transactional
import tools.jackson.databind.ObjectMapper
import kotlin.coroutines.CoroutineContext

@Primary
@Service
class DocumentAiTranslationServiceEeImpl(
  private val documentRepository: DocumentRepository,
  private val documentService: DocumentService,
  private val projectService: ProjectService,
  private val languageService: LanguageService,
  private val translationService: TranslationService,
  private val promptService: PromptServiceEeImpl,
  private val glossaryTermService: GlossaryTermService,
  private val projectFeatureGuard: ProjectFeatureGuard,
  private val objectMapper: ObjectMapper,
  private val llmProviderService: LlmProviderService,
  private val llmProviderResolver: LlmProviderResolver,
  private val securityService: SecurityService,
  private val batchJobService: BatchJobService,
  private val authenticationFacade: AuthenticationFacade,
  private val lockingProvider: LockingProvider,
  private val transactionManager: PlatformTransactionManager,
) : DocumentAiTranslationService,
  Logging {
  private class Request(
    val project: ProjectDto,
    val documentName: String,
    val maxSourceChars: Int,
    val source: LanguageDto,
    val target: LanguageDto,
    val before: List<ContextParagraph>,
    val after: List<ContextParagraph>,
    val context: DocumentAiContext?,
    val coroutineContext: CoroutineContext,
  )

  private class Chunk(
    val project: ProjectDto,
    val documentName: String,
    val documentVersion: Int,
    val params: DocumentAiTranslationJobParams,
    val keyIds: List<Long>,
    val beforeIds: List<Long>,
    val afterIds: List<Long>,
    val source: LanguageDto,
    val translations: Map<Pair<Long, Long>, Translation>,
    val coroutineContext: CoroutineContext,
  ) {
    fun text(
      keyId: Long,
      language: LanguageDto,
    ) = translations[keyId to language.id]?.text?.takeIf { it.isNotBlank() }

    fun context(
      ids: List<Long>,
      target: LanguageDto,
    ) = ids.mapNotNull { id -> text(id, source)?.let { ContextParagraph(it, text(id, target)) } }

    fun needsTranslation(
      keyId: Long,
      target: LanguageDto,
    ): Boolean {
      if (text(keyId, source) == null) return false
      val existing = translations[keyId to target.id]
      if (existing?.state == TranslationState.REVIEWED) return false
      return params.overwriteExisting || existing?.text.isNullOrBlank()
    }
  }

  @Transactional
  fun start(
    project: Project,
    documentId: Long,
    request: DocumentAiTranslateRequest,
  ): BatchJob {
    val languages = languageService.findByTags(request.languageTags, project.id).filter { !it.base }
    if (languages.size != request.languageTags.toSet().size) throw NotFoundException(Message.LANGUAGE_NOT_FOUND)
    val languageIds = languages.map { it.id }
    securityService.checkLanguageTranslatePermission(project.id, languageIds)
    requireDefaultLlmProvider(project.organizationOwner.id)
    val keyIds = documentService.keyIdsInDocumentOrder(project.id, documentId, request.keyIds)
    if (keyIds.isEmpty()) throw BadRequestException(Message.DOCUMENT_HAS_NO_TEXT)
    securityService.checkBranchModifyByKeyIds(project, keyIds)
    return batchJobService.startJob(
      DocumentAiTranslationRequest(documentId, keyIds, languageIds, request.overwriteExisting),
      project,
      authenticationFacade.authenticatedUserEntity,
      BatchJobType.DOCUMENT_AI_TRANSLATE,
    )
  }

  /** Languages to AI translate an upload to, none when auto-translation is off. */
  fun autoTranslateLanguageTags(
    project: Project,
    autoTranslate: Boolean?,
    languageTags: List<String>?,
  ): List<String> {
    if (!(autoTranslate ?: project.documentAutoTranslate)) return emptyList()
    val languages = languageService.getProjectLanguages(project.id).filter { !it.base }
    if (languageTags != null) {
      if (!languages.map { it.tag }.containsAll(languageTags)) throw NotFoundException(Message.LANGUAGE_NOT_FOUND)
      return languageTags.distinct()
    }
    val ids = project.documentAutoTranslateLanguageIds
    return languages.filter { ids == null || it.id in ids }.map { it.tag }
  }

  fun getSettings(project: Project) =
    DocumentSettings(project.documentAutoTranslate, project.documentAutoTranslateLanguageIds)

  @Transactional
  fun updateSettings(
    projectId: Long,
    settings: DocumentSettings,
  ): DocumentSettings {
    val project = projectService.get(projectId)
    project.documentAutoTranslate = settings.autoTranslate
    project.documentAutoTranslateLanguageIds = settings.autoTranslateLanguageIds
    projectService.save(project)
    return getSettings(project)
  }

  private fun requireDefaultLlmProvider(organizationId: Long) {
    llmProviderResolver.resolveProviderName(organizationId, LlmPropertiesService.DEFAULT_PROVIDER_ALIAS)
  }

  override fun translateChunk(
    job: BatchJobDto,
    keyIds: List<Long>,
    coroutineContext: CoroutineContext,
  ): DocumentAiTranslationService.ChunkResult {
    val chunk = loadChunk(job, keyIds, coroutineContext)
    val targets =
      languageService.getProjectLanguages(chunk.project.id).filter {
        it.id in chunk.params.targetLanguageIds && !it.base
      }
    val maxSourceChars = maxSourceChars(chunk.project)
    val pending = targets.filter { target -> chunk.keyIds.any { chunk.needsTranslation(it, target) } }
    val context = documentContext(job, chunk, pending)
    val failed = targets.flatMap { translateTarget(chunk, it, maxSourceChars, context) }
    return DocumentAiTranslationService.ChunkResult(failedKeyIds = failed.toSet())
  }

  private fun loadChunk(
    job: BatchJobDto,
    keyIds: List<Long>,
    coroutineContext: CoroutineContext,
  ): Chunk {
    val params = objectMapper.convertValue(job.params, DocumentAiTranslationJobParams::class.java)
    val project = projectService.getDto(job.projectId ?: throw documentGone())
    if (!projectFeatureGuard.isFeatureEnabled(Feature.DOCUMENT_TRANSLATION, project)) {
      throw FailedDontRequeueException(Message.FEATURE_NOT_ENABLED, listOf(), IllegalStateException())
    }
    val document = documentRepository.findByProjectIdAndId(project.id, params.documentId) ?: throw documentGone()
    val window = documentService.segmentsAround(document.id, keyIds, DocumentAiTranslationPrompt.CONTEXT_SIZE)
    val windowKeyIds = window.map { it.key.id }
    val requestedKeyIds = keyIds.toSet()
    val chunkKeyIds = windowKeyIds.filter { it in requestedKeyIds }
    val (beforeIds, afterIds) = DocumentAiTranslationPrompt.contextAround(windowKeyIds, chunkKeyIds)
    val languages = languageService.getProjectLanguages(project.id)
    val source = languages.first { it.base }
    val tags = languages.filter { it.base || it.id in params.targetLanguageIds }.map { it.tag }
    val translations =
      translationService
        .getForKeys(chunkKeyIds + beforeIds + afterIds, tags)
        .associateBy { it.key.id to it.language.id }
    return Chunk(
      project,
      document.name,
      document.version,
      params,
      chunkKeyIds,
      beforeIds,
      afterIds,
      source,
      translations,
      coroutineContext,
    )
  }

  private fun documentGone() = FailedDontRequeueException(Message.DOCUMENT_NOT_FOUND, listOf(), IllegalStateException())

  private fun translateTarget(
    chunk: Chunk,
    target: LanguageDto,
    maxSourceChars: Int,
    context: DocumentAiContext?,
  ): List<Long> {
    val toTranslate = chunk.keyIds.filter { chunk.needsTranslation(it, target) }
    if (toTranslate.isEmpty()) return emptyList()
    val items = toTranslate.mapIndexed { index, keyId -> Item("${index + 1}", chunk.text(keyId, chunk.source)!!) }
    val request =
      Request(
        chunk.project,
        chunk.documentName,
        maxSourceChars,
        chunk.source,
        target,
        chunk.context(chunk.beforeIds, target),
        chunk.context(chunk.afterIds, target),
        context,
        chunk.coroutineContext,
      )
    val results = translate(request, items)
    return toTranslate.filterIndexed { index, keyId ->
      val result = results[items[index].id] ?: return@filterIndexed true
      val existing = chunk.translations[keyId to target.id]
      save(existing ?: translationService.getOrCreate(chunk.project.id, keyId, target.id), result)
      false
    }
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

  private fun translate(
    request: Request,
    items: List<Item>,
  ): Map<String, String> =
    DocumentAiTranslationPrompt
      .split(items, maxChars = request.maxSourceChars)
      .flatMap { batch ->
        val first = requestValidTranslations(request, batch)
        val retry = batch.filter { it.id !in first }
        if (retry.isEmpty()) return@flatMap first.entries
        first.entries + requestValidTranslations(request, retry, allowMissingTags = true).entries
      }.associate { it.key to it.value }

  private fun requestValidTranslations(
    request: Request,
    items: List<Item>,
    allowMissingTags: Boolean = false,
  ): Map<String, String> {
    request.coroutineContext.ensureActive()
    val glossary = glossary(request, items)
    val prompt =
      DocumentAiTranslationPrompt.render(
        DocumentAiTranslationPrompt.Input(
          documentName = request.documentName,
          sourceLanguage = "${request.source.name} (${request.source.tag})",
          targetLanguage = "${request.target.name} (${request.target.tag})",
          projectDescription = request.project.aiTranslatorPromptDescription,
          languageNote = request.target.aiTranslatorPromptDescription,
          glossary = glossary,
          before = request.before,
          after = request.after,
          items = items,
          documentSummary = request.context?.summary,
          terms =
            request.context?.let { context ->
              val glossarySources = glossary.mapNotNull { (it["source"] as? String)?.lowercase() }.toSet()
              DocumentAiContextPrompt.termsFor(context, request.target.tag, glossarySources)
            } ?: listOf(),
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
          ).flatMap { requestValidTranslations(request, it, allowMissingTags).entries }
          .associate { it.key to it.value }
      }
    val sources = items.associate { it.id to it.text }
    return DocumentAiTranslationPrompt
      .parse(response.response, sources.keys, objectMapper)
      .filter { (id, text) -> DocumentAiTranslationPrompt.isValid(sources.getValue(id), text, allowMissingTags) }
  }

  /** Extracted once per document version and language set; parallel chunks wait for the one extracting it. */
  private fun documentContext(
    job: BatchJobDto,
    chunk: Chunk,
    targets: List<LanguageDto>,
  ): DocumentAiContext? {
    if (targets.isEmpty()) return null
    val documentId = chunk.params.documentId
    val tags = targets.map { it.tag }
    val context =
      lockingProvider.withLocking("document-ai-context-$documentId") {
        val stored =
          documentRepository.findAiContext(documentId)?.let {
            runCatching { objectMapper.readValue(it, DocumentAiContext::class.java) }.getOrNull()
          }
        val current = stored?.takeIf { it.version == chunk.documentVersion }
        val reusable = current?.takeIf { it.summary != null || it.jobId == job.id }
        if (reusable != null && reusable.languages.containsAll(tags)) return@withLocking reusable
        val languages = (tags + current?.languages.orEmpty()).distinct()
        val extracted =
          (extractContext(chunk, languages) ?: DocumentAiContext())
            .copy(version = chunk.documentVersion, languages = languages, jobId = job.id)
        executeInNewTransaction(transactionManager) {
          documentRepository.updateAiContext(documentId, objectMapper.writeValueAsString(extracted))
        }
        extracted
      }
    if (context.summary == null && context.terms.isEmpty()) return null
    return context
  }

  private fun extractContext(
    chunk: Chunk,
    languageTags: List<String>,
  ): DocumentAiContext? {
    try {
      chunk.coroutineContext.ensureActive()
      val keyIds = documentService.keyIdsInDocumentOrder(chunk.project.id, chunk.params.documentId, null)
      val texts = translationService.getForKeys(keyIds, listOf(chunk.source.tag)).associate { it.key.id to it.text }
      val targets = languageService.getProjectLanguages(chunk.project.id).filter { it.tag in languageTags }
      val prompt =
        DocumentAiContextPrompt.render(
          chunk.documentName,
          "${chunk.source.name} (${chunk.source.tag})",
          targets.map { "${it.name} (${it.tag})" },
          DocumentAiContextPrompt.plainText(keyIds.mapNotNull { texts[it] }),
        )
      val params =
        LlmParams(
          messages = listOf(LlmParams.Companion.LlmMessage(LlmParams.Companion.LlmMessageType.TEXT, prompt)),
          shouldOutputJson = true,
          priority = LlmProviderPriority.LOW,
          responseSchema = DocumentAiContextPrompt.SCHEMA,
        )
      val organizationId = chunk.project.organizationOwnerId
      val response = promptService.callProviderAndChargeCredits(organizationId, params, contextProvider(organizationId))
      val context = DocumentAiContextPrompt.parse(response.response, languageTags, objectMapper)
      if (context == null) logger.warn("Document ${chunk.params.documentId}: unusable AI context response")
      return context
    } catch (e: Exception) {
      if (e is CancellationException) throw e
      logger.warn("Document ${chunk.params.documentId}: AI context extraction failed", e)
      return null
    }
  }

  private fun contextProvider(organizationId: Long): String =
    (llmProviderService.getAll(organizationId) + llmProviderService.getAllServerProviders())
      .firstOrNull { it.model?.startsWith("claude-haiku") == true }
      ?.name ?: LlmPropertiesService.DEFAULT_PROVIDER_ALIAS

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
