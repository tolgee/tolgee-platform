package io.tolgee.service.key.utils

import io.tolgee.component.KeyCustomValuesValidator
import io.tolgee.constants.Message
import io.tolgee.constants.ValidationConstants
import io.tolgee.dtos.request.translation.ImportKeysItemDto
import io.tolgee.exceptions.BadRequestException
import io.tolgee.formats.convertToPluralIfAnyIsPlural
import io.tolgee.model.Project
import io.tolgee.model.key.Key
import io.tolgee.model.key.KeyCodeReference
import io.tolgee.model.key.KeyComment
import io.tolgee.model.key.KeyMeta
import io.tolgee.model.key.Namespace
import io.tolgee.security.authentication.AuthenticationFacade
import io.tolgee.service.branching.BranchService
import io.tolgee.service.key.KeyMetaService
import io.tolgee.service.key.KeyService
import io.tolgee.service.key.NamespaceService
import io.tolgee.service.key.TagService
import io.tolgee.service.language.LanguageService
import io.tolgee.service.security.SecurityService
import io.tolgee.service.translation.TranslationService
import io.tolgee.util.getSafeNamespace
import io.tolgee.util.nullIfEmpty
import org.springframework.context.ApplicationContext

class KeysImporter(
  private val applicationContext: ApplicationContext,
  val keys: List<ImportKeysItemDto>,
  val project: Project,
  val branch: String?,
) {
  private val translationService: TranslationService = applicationContext.getBean(TranslationService::class.java)
  private val keyService: KeyService = applicationContext.getBean(KeyService::class.java)
  private val namespaceService: NamespaceService = applicationContext.getBean(NamespaceService::class.java)
  private val languageService: LanguageService = applicationContext.getBean(LanguageService::class.java)
  private val tagService: TagService = applicationContext.getBean(TagService::class.java)
  private val securityService: SecurityService = applicationContext.getBean(SecurityService::class.java)
  private val keyMetaService: KeyMetaService = applicationContext.getBean(KeyMetaService::class.java)
  private val branchService: BranchService = applicationContext.getBean(BranchService::class.java)
  private val keyCustomValuesValidator: KeyCustomValuesValidator =
    applicationContext.getBean(KeyCustomValuesValidator::class.java)
  private val authenticationFacade: AuthenticationFacade =
    applicationContext.getBean(AuthenticationFacade::class.java)

  fun import(): List<Key> {
    val languageTags = keys.flatMap { it.translations.keys }.toSet()
    if (languageTags.isNotEmpty()) {
      securityService.checkLanguageTranslatePermissionByTag(project.id, languageTags)
    }
    val branchEntity = branchService.getActiveOrDefault(project.id, branch)

    val existing =
      keyService
        .getAllByBranch(project.id, branch)
        .associateBy { it.namespace?.name to it.name }
        .toMutableMap()
    val namespaces = mutableMapOf<String, Namespace>()
    namespaceService.getAllInProject(project.id).associateByTo(namespaces) { it.name }
    val languages = languageService.findEntitiesByTags(languageTags, project.id).associateBy { it.tag }

    val created = mutableListOf<Key>()
    val toTag = mutableMapOf<Key, List<String>>()
    val keyMetasToSave = mutableListOf<KeyMeta>()
    val updatedTranslationIds = mutableListOf<Long>()
    val commentsToSave = mutableListOf<KeyComment>()
    val codeReferencesToSave = mutableListOf<KeyCodeReference>()

    keys.forEach { keyDto ->
      val safeNamespace = getSafeNamespace(keyDto.namespace)
      val namespaceKeyPair = safeNamespace to keyDto.name
      val isNewKey = !existing.containsKey(namespaceKeyPair)
      if (isNewKey) {
        val key =
          Key(
            name = keyDto.name,
            project = project,
          ).apply {
            if (safeNamespace != null && safeNamespace !in namespaces) {
              namespaceService.create(safeNamespace, project.id)?.let { ns ->
                namespaces[safeNamespace] = ns
              }
            }
            this.namespace = namespaces[safeNamespace]
            this.branch = branchEntity ?: project.getDefaultBranch()
          }

        val convertedToPlurals = keyDto.translations.convertToPluralIfAnyIsPlural()
        if (convertedToPlurals != null) {
          key.isPlural = true
          key.pluralArgName = convertedToPlurals.argName
        }
        keyService.save(key)
        created.add(key)

        val translations = convertedToPlurals?.convertedStrings ?: keyDto.translations
        translations.entries.forEach { (languageTag, value) ->
          languages[languageTag]?.let { language ->
            val translation = translationService.setTranslationText(key, language, value)
            updatedTranslationIds.add(translation.id)
          }
        }
        existing[namespaceKeyPair] = key

        val tags = validTags(keyDto)
        if (tags.isNotEmpty()) {
          toTag[key] = tags
        }
        buildKeyMeta(key, keyDto)?.let { keyMeta ->
          keyMetasToSave.add(keyMeta)
          commentsToSave.addAll(keyMeta.comments)
          codeReferencesToSave.addAll(keyMeta.codeReferences)
        }
      }
    }

    tagService.tagKeys(toTag)
    keyMetaService.saveAll(keyMetasToSave)
    keyMetaService.saveAllComments(commentsToSave)
    keyMetaService.saveAllCodeReferences(codeReferencesToSave)
    return created
  }

  private fun validTags(keyDto: ImportKeysItemDto): List<String> {
    val tags =
      keyDto.tags
        .orEmpty()
        .map { it.trim() }
        .filter { it.isNotEmpty() }
    if (tags.any { it.length > ValidationConstants.MAX_TAG_LENGTH }) {
      throw BadRequestException(Message.TAG_TOO_LOG)
    }
    return tags
  }

  private fun buildKeyMeta(
    key: Key,
    keyDto: ImportKeysItemDto,
  ): KeyMeta? {
    val hasMeta =
      keyDto.description != null ||
        keyDto.custom != null ||
        !keyDto.usageContext.isNullOrEmpty() ||
        !keyDto.comments.isNullOrEmpty() ||
        !keyDto.codeReferences.isNullOrEmpty()
    if (!hasMeta) return null

    val keyMeta = key.keyMeta ?: KeyMeta(key = key)
    key.keyMeta = keyMeta
    keyMeta.description = keyDto.description
    keyMeta.usageContext = keyDto.usageContext?.nullIfEmpty()
    keyDto.custom?.let {
      keyCustomValuesValidator.validate(it)
      keyMeta.custom = it.toMutableMap()
    }
    val author = authenticationFacade.authenticatedUserEntity
    keyDto.comments?.filter { it.isNotBlank() }?.forEach { commentText ->
      if (commentText.length > KeyComment.TEXT_MAX_LENGTH) {
        throw BadRequestException(Message.KEY_COMMENT_TOO_LONG, listOf(KeyComment.TEXT_MAX_LENGTH))
      }
      keyMeta.addComment(author) { text = commentText }
    }
    keyDto.codeReferences?.filter { it.path.isNotBlank() }?.forEach { ref ->
      keyMeta.addCodeReference(author) {
        path = ref.path
        line = ref.line
      }
    }
    return keyMeta
  }
}
