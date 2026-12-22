package io.tolgee.ee.service.document

import io.tolgee.activity.ActivityHolder
import io.tolgee.activity.data.ActivityType
import io.tolgee.component.fileStorage.FileStorage
import io.tolgee.constants.FileStoragePath
import io.tolgee.constants.Message
import io.tolgee.dtos.cacheable.LanguageDto
import io.tolgee.ee.data.document.DocumentSettings
import io.tolgee.ee.service.document.DocumentUploadPreparer.PreparedUpload
import io.tolgee.exceptions.BadRequestException
import io.tolgee.exceptions.NotFoundException
import io.tolgee.formats.docx.DocxRebuilder
import io.tolgee.formats.docx.DocxSegment
import io.tolgee.model.Language
import io.tolgee.model.Project
import io.tolgee.model.document.Document
import io.tolgee.model.document.DocumentFormat
import io.tolgee.model.document.DocumentSegment
import io.tolgee.model.document.ProjectType
import io.tolgee.model.enums.Scope
import io.tolgee.model.enums.TranslationState
import io.tolgee.model.key.Key
import io.tolgee.model.key.KeyMeta
import io.tolgee.model.translation.Translation
import io.tolgee.repository.TranslationRepository
import io.tolgee.repository.document.DocumentRepository
import io.tolgee.repository.document.DocumentSegmentRepository
import io.tolgee.service.branching.BranchService
import io.tolgee.service.key.KeyService
import io.tolgee.service.language.LanguageService
import io.tolgee.service.project.ProjectService
import io.tolgee.service.security.SecurityService
import io.tolgee.service.translation.TranslationService
import io.tolgee.util.Logging
import io.tolgee.util.logger
import org.apache.commons.codec.digest.DigestUtils
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.transaction.support.TransactionSynchronization
import org.springframework.transaction.support.TransactionSynchronizationManager
import java.util.UUID

@Service
class DocumentService(
  private val documentRepository: DocumentRepository,
  private val documentSegmentRepository: DocumentSegmentRepository,
  private val translationRepository: TranslationRepository,
  private val projectService: ProjectService,
  private val keyService: KeyService,
  private val branchService: BranchService,
  private val translationService: TranslationService,
  private val languageService: LanguageService,
  private val fileStorage: FileStorage,
  private val securityService: SecurityService,
  private val activityHolder: ActivityHolder,
) : Logging {
  data class Stats(
    val segmentCount: Int,
    val wordCount: Int,
    val stateCounts: Map<String, Map<TranslationState, Int>>,
  )

  class RebuiltDocument(
    val document: Document,
    val docx: ByteArray,
    /** Changes whenever the document or any of its translations in the language changes. */
    val revision: String,
    /** Text shown for each segment in segment order: the translation, or the source when untranslated. */
    val segmentTexts: List<Pair<Long, String>>,
  )

  fun list(
    projectId: Long,
    pageable: Pageable,
  ): Page<Document> = documentRepository.findAllByProjectId(projectId, pageable)

  fun count(projectId: Long): Int = documentRepository.countByProjectId(projectId).toInt()

  fun get(
    projectId: Long,
    documentId: Long,
  ): Document =
    documentRepository.findByProjectIdAndId(projectId, documentId)
      ?: throw NotFoundException(Message.DOCUMENT_NOT_FOUND)

  fun getAll(
    projectId: Long,
    documentIds: List<Long>,
  ): List<Document> {
    val byId = documentRepository.findAllByProjectIdAndIdIn(projectId, documentIds).associateBy { it.id }
    return documentIds.map { byId[it] ?: throw NotFoundException(Message.DOCUMENT_NOT_FOUND) }
  }

  fun getSettings(project: Project): DocumentSettings {
    val existingLanguageIds = languageService.getProjectLanguages(project.id).map { it.id }.toSet()
    return DocumentSettings(
      project.documentAutoTranslate,
      project.documentAutoTranslateLanguageIds?.filter { it in existingLanguageIds },
    )
  }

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

  @Transactional(readOnly = true)
  fun getWorkingDocx(
    projectId: Long,
    documentId: Long,
  ): Pair<Document, ByteArray> {
    val document = get(projectId, documentId)
    projectService.get(projectId).baseLanguage?.let {
      securityService.checkLanguageViewPermissionByTag(projectId, listOf(it.tag))
    }
    return document to fileStorage.readFile(document.storedFileName)
  }

  @Transactional
  fun upload(
    projectId: Long,
    upload: PreparedUpload,
    replacedDocumentId: Long? = null,
  ): Document {
    val project = projectService.get(projectId)
    if (project.type != ProjectType.DOCUMENTS) throw BadRequestException(Message.PROJECT_IS_NOT_DOCUMENTS_PROJECT)
    val baseLanguage = project.baseLanguage ?: throw IllegalStateException("Project has no base language")
    securityService.checkLanguageTranslatePermissionsByTag(setOf(baseLanguage.tag), projectId, null)
    securityService.checkBranchModify(project, null)

    val existing =
      replacedDocumentId?.let { get(projectId, it) }
        ?: documentRepository.findByProjectIdAndName(projectId, upload.name)
    if (existing != null) return replace(existing, upload, project, baseLanguage)

    val document =
      documentRepository.save(
        Document(
          project,
          upload.name,
          upload.format,
          1,
          storeFile(projectId, upload.docx, "docx"),
          upload.pdf?.let { storeFile(projectId, it, "pdf") },
        ),
      )
    val keys = createKeys(project, document, upload.segments, baseLanguage)
    documentSegmentRepository.saveAll(upload.segments.zip(keys) { segment, key -> segment.toEntity(document, key) })
    return document
  }

  /**
   * Keeps the key of every paragraph whose source text did not change. A changed paragraph gets a new key; when the
   * paragraph at the same position in the old version is gone, its translations move to the new key as outdated.
   */
  private fun replace(
    document: Document,
    upload: PreparedUpload,
    project: Project,
    baseLanguage: Language,
  ): Document {
    securityService.checkProjectPermission(project.id, Scope.KEYS_DELETE)
    securityService.checkLanguageTranslatePermissionsByTag(project.languages.map { it.tag }.toSet(), project.id, null)
    activityHolder.activity = ActivityType.DOCUMENT_REPLACE

    val segments = upload.segments
    val oldSegments = documentSegmentRepository.findAllByDocumentIdOrderByPosition(document.id)
    val reusedKeys = reusedKeysByText(segments, oldSegments, baseLanguage)
    val reusedKeyIds = reusedKeys.mapNotNull { it?.id }.toSet()
    val unusedOldKeysByPosition =
      oldSegments.filter { it.key.id !in reusedKeyIds }.associate { it.position to it.key }
    val changedIndices = segments.indices.filter { reusedKeys[it] == null }

    documentSegmentRepository.deleteAll(oldSegments)
    documentSegmentRepository.flush()
    replaceStoredFiles(document, upload)

    val newKeys =
      changedIndices.zip(createKeys(project, document, changedIndices.map { segments[it] }, baseLanguage)).toMap()
    val keys = segments.indices.map { reusedKeys[it] ?: newKeys.getValue(it) }
    val outdatedCopies =
      newKeys.entries
        .mapNotNull { (index, newKey) -> unusedOldKeysByPosition[segments[index].position]?.let { it.id to newKey } }
        .toMap()
    copyAsOutdated(outdatedCopies, project, baseLanguage)
    documentSegmentRepository.saveAll(segments.zip(keys) { segment, key -> segment.toEntity(document, key) })

    val unusedKeyIds = unusedOldKeysByPosition.values.map { it.id }
    if (unusedKeyIds.isNotEmpty()) keyService.softDeleteMultiple(unusedKeyIds)
    return document
  }

  /** The old key of the same base text for each new segment, each old key used once, or null. */
  private fun reusedKeysByText(
    segments: List<DocxSegment>,
    oldSegments: List<DocumentSegment>,
    baseLanguage: Language,
  ): List<Key?> {
    val baseTexts =
      translationRepository
        .findAllWithKeyAndLanguageByKeyIdInAndLanguageIdIn(oldSegments.map { it.key.id }, listOf(baseLanguage.id))
        .associate { it.key.id to it.text }
    val unusedByText = oldSegments.groupByTo(mutableMapOf()) { baseTexts[it.key.id] }
    return segments.map { unusedByText[it.text]?.removeFirstOrNull()?.key }
  }

  private fun replaceStoredFiles(
    document: Document,
    upload: PreparedUpload,
  ) {
    val projectId = document.project.id
    val oldFiles = listOfNotNull(document.storedFileName, document.sourceFileName.takeIf { upload.pdf != null })
    document.version++
    document.storedFileName = storeFile(projectId, upload.docx, "docx")
    upload.pdf?.let {
      document.sourceFileName = storeFile(projectId, it, "pdf")
      document.format = DocumentFormat.PDF
    }
    documentRepository.save(document)
    oldFiles.forEach { deleteFileAfterCompletion(it, onlyOnRollback = false) }
  }

  @Transactional
  fun delete(
    projectId: Long,
    documentId: Long,
  ) {
    val document = get(projectId, documentId)
    val segments = documentSegmentRepository.findAllByDocumentIdOrderByPosition(document.id)
    val keyIds = segments.map { it.key.id }
    securityService.checkBranchModifyByKeyIds(document.project, keyIds)
    documentSegmentRepository.deleteAll(segments)
    documentRepository.delete(document)
    if (keyIds.isNotEmpty()) keyService.softDeleteMultiple(keyIds)
    listOfNotNull(document.storedFileName, document.sourceFileName).forEach {
      deleteFileAfterCompletion(it, onlyOnRollback = false)
    }
  }

  /** The document's keys in document order, only the [requested] ones when given. */
  fun keyIdsInDocumentOrder(
    projectId: Long,
    documentId: Long,
    requested: Collection<Long>?,
  ): List<Long> {
    val document = get(projectId, documentId)
    val keyIds = documentSegmentRepository.findAllByDocumentIdOrderByPosition(document.id).map { it.key.id }
    if (requested == null) return keyIds
    val requestedSet = requested.toSet()
    if (!keyIds.containsAll(requestedSet)) throw BadRequestException(Message.KEY_NOT_FROM_PROJECT)
    return keyIds.filter { it in requestedSet }
  }

  /** Segments from [contextSize] before the first to [contextSize] after the last segment of the [keyIds]. */
  fun segmentsAround(
    documentId: Long,
    keyIds: Collection<Long>,
    contextSize: Int,
  ): List<DocumentSegment> {
    val positions = documentSegmentRepository.getPositionsOfKeys(documentId, keyIds)
    if (positions.isEmpty()) return emptyList()
    return documentSegmentRepository.findAllByDocumentIdAndPositionBetween(
      documentId,
      positions.min() - contextSize,
      positions.max() + contextSize,
    )
  }

  @Transactional(readOnly = true)
  fun rebuild(
    projectId: Long,
    documentId: Long,
    languageTag: String,
  ): RebuiltDocument {
    val document = get(projectId, documentId)
    val project = projectService.get(projectId)
    val language = findLanguage(projectId, languageTag)
    val baseLanguageId = project.baseLanguage?.id ?: language.id
    val segments = documentSegmentRepository.findAllByDocumentIdOrderByPosition(document.id)
    val translations =
      translationRepository
        .findAllWithKeyAndLanguageByKeyIdInAndLanguageIdIn(
          segments.map { it.key.id },
          setOf(language.id, baseLanguageId),
        ).filter { !it.text.isNullOrEmpty() }
    val translated = translations.filter { it.language.id == language.id }.associate { it.key.id to it.text!! }
    val base = translations.filter { it.language.id == baseLanguageId }.associate { it.key.id to it.text!! }

    val docx =
      DocxRebuilder.rebuild(
        fileStorage.readFile(document.storedFileName).inputStream(),
        segments.mapNotNull { segment -> translated[segment.key.id]?.let { segment.position to it } }.toMap(),
      )
    return RebuiltDocument(
      document = document,
      docx = docx,
      revision = revision(document, language),
      segmentTexts = segments.map { it.key.id to (translated[it.key.id] ?: base[it.key.id] ?: "") },
    )
  }

  /** The [RebuiltDocument.revision] the document would have now, without rebuilding it. */
  @Transactional(readOnly = true)
  fun revision(
    projectId: Long,
    documentId: Long,
    languageTag: String,
  ): String = revision(get(projectId, documentId), findLanguage(projectId, languageTag))

  private fun revision(
    document: Document,
    language: LanguageDto,
  ): String {
    val translations = documentSegmentRepository.getTranslationRevision(document.id, language.id)
    val lastChange = translations.lastUpdate?.time
    return "${document.id}:${document.version}:${language.tag}:${translations.translationCount}:$lastChange"
  }

  fun getLanguages(
    projectId: Long,
    languageTags: Collection<String>,
  ): List<LanguageDto> = languageTags.map { findLanguage(projectId, it) }

  private fun findLanguage(
    projectId: Long,
    languageTag: String,
  ) = languageService.findByTag(languageTag, projectId)
    ?: throw NotFoundException(Message.LANGUAGE_NOT_FOUND)

  fun getStats(
    projectId: Long,
    documentIds: Collection<Long>,
  ): Map<Long, Stats> {
    if (documentIds.isEmpty()) return emptyMap()
    val languages = languageService.getProjectLanguages(projectId)
    val baseLanguageId = languages.find { it.base }?.id ?: return emptyMap()
    val sizes = documentSegmentRepository.getSizes(documentIds, baseLanguageId).associateBy { it.documentId }
    val counts = documentSegmentRepository.getStateCounts(documentIds).groupBy { it.documentId }

    return documentIds.associateWith { documentId ->
      val size = sizes[documentId]
      val segmentCount = size?.segmentCount?.toInt() ?: 0
      val documentCounts = counts[documentId] ?: emptyList()
      val stateCounts =
        languages.associate { language ->
          val byState =
            documentCounts
              .filter { it.languageTag == language.tag }
              .associate { it.state to it.translationCount.toInt() }
          language.tag to byState + (TranslationState.UNTRANSLATED to segmentCount - byState.values.sum())
        }
      Stats(segmentCount, size?.wordCount?.toInt() ?: 0, stateCounts)
    }
  }

  // No query may run between these saves: each one auto-flushes the whole session, quadratic in the paragraph count
  private fun createKeys(
    project: Project,
    document: Document,
    segments: List<DocxSegment>,
    baseLanguage: Language,
  ): List<Key> {
    val branch = branchService.getDefaultBranch(project.id)
    val keys =
      segments.map { segment ->
        Key(name = keyName(document, segment), project = project).also { key ->
          key.branch = branch
          key.keyMeta = KeyMeta(key).apply { description = segment.blockType }
          key.translations.add(newTranslation(key, baseLanguage, segment.text))
        }
      }
    keyService.saveAll(keys)
    translationService.saveAll(keys.flatMap { it.translations })
    return keys
  }

  private fun keyName(
    document: Document,
    segment: DocxSegment,
  ): String =
    "${document.name.take(100)}/p${segment.position + 1}-" +
      DigestUtils.sha256Hex("${document.id}:${document.version}:${segment.position}:${segment.text}").take(6)

  private fun newTranslation(
    key: Key,
    language: Language,
    text: String?,
  ) = Translation(text).also {
    it.key = key
    it.language = language
  }

  private fun copyAsOutdated(
    newKeysByOldKeyId: Map<Long, Key>,
    project: Project,
    baseLanguage: Language,
  ) {
    if (newKeysByOldKeyId.isEmpty()) return
    val otherLanguages = project.languages.filter { it.id != baseLanguage.id }
    val copies =
      translationRepository
        .findAllWithKeyAndLanguageByKeyIdInAndLanguageIdIn(newKeysByOldKeyId.keys, otherLanguages.map { it.id })
        .filter { !it.text.isNullOrEmpty() }
        .map { old ->
          val key = newKeysByOldKeyId.getValue(old.key.id)
          newTranslation(key, old.language, old.text).also {
            it.outdated = true
            key.translations.add(it)
          }
        }
    translationService.saveAll(copies)
  }

  private fun DocxSegment.toEntity(
    document: Document,
    key: Key,
  ) = DocumentSegment(document, key, position, blockType)

  private fun storeFile(
    projectId: Long,
    bytes: ByteArray,
    extension: String,
  ): String {
    val path = "${FileStoragePath.DOCUMENTS}/$projectId/${UUID.randomUUID()}.$extension"
    fileStorage.storeFile(path, bytes)
    deleteFileAfterCompletion(path, onlyOnRollback = true)
    return path
  }

  private fun deleteFileAfterCompletion(
    path: String,
    onlyOnRollback: Boolean,
  ) {
    TransactionSynchronizationManager.registerSynchronization(
      object : TransactionSynchronization {
        override fun afterCompletion(status: Int) {
          val committed = status == TransactionSynchronization.STATUS_COMMITTED
          if (committed == onlyOnRollback) return
          try {
            fileStorage.deleteFile(path)
          } catch (e: Exception) {
            logger.warn("Cannot delete document file $path", e)
          }
        }
      },
    )
  }
}
