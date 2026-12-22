package io.tolgee.ee.service.document

import io.tolgee.component.fileStorage.FileStorage
import io.tolgee.constants.FileStoragePath
import io.tolgee.constants.Message
import io.tolgee.dtos.cacheable.LanguageDto
import io.tolgee.dtos.cacheable.ProjectDto
import io.tolgee.exceptions.BadRequestException
import io.tolgee.exceptions.NotFoundException
import io.tolgee.formats.docx.DocxRebuilder
import io.tolgee.formats.docx.DocxSegment
import io.tolgee.formats.docx.DocxSegmenter
import io.tolgee.formats.pdf.PdfConversionException
import io.tolgee.formats.pdf.PdfToDocxConverter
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
import jakarta.annotation.PreDestroy
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.transaction.support.TransactionSynchronization
import org.springframework.transaction.support.TransactionSynchronizationManager
import java.io.IOException
import java.security.MessageDigest
import java.util.UUID
import java.util.concurrent.ExecutionException
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException
import java.util.zip.ZipInputStream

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
) : Logging {
  companion object {
    const val MAX_FILE_SIZE = 50L * 1024 * 1024
    const val MAX_SEGMENTS = 20_000
    const val MAX_UNCOMPRESSED_SIZE = 200L * 1024 * 1024
    const val PDF_CONVERSION_TIMEOUT_SECONDS = 120L
    private val ZIP_MAGIC = byteArrayOf(0x50, 0x4B, 0x03, 0x04)
  }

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

  fun get(
    projectId: Long,
    documentId: Long,
  ): Document =
    documentRepository.findByProjectIdAndId(projectId, documentId)
      ?: throw NotFoundException(Message.DOCUMENT_NOT_FOUND)

  class PreparedUpload(
    val name: String,
    val format: DocumentFormat,
    val docx: ByteArray,
    val pdf: ByteArray?,
  )

  // shortcut: two conversions at a time per instance, move to a batch job when uploads queue up
  private val pdfConversionExecutor = Executors.newFixedThreadPool(2)

  @PreDestroy
  fun shutdown() {
    pdfConversionExecutor.shutdownNow()
  }

  /** Validates the file and converts a PDF to DOCX, outside of any transaction because conversion is slow. */
  fun prepareUpload(
    project: ProjectDto,
    fileName: String,
    bytes: ByteArray,
  ): PreparedUpload {
    if (project.type != ProjectType.DOCUMENTS) throw BadRequestException(Message.PROJECT_IS_NOT_DOCUMENTS_PROJECT)
    if (bytes.size > MAX_FILE_SIZE) throw BadRequestException(Message.DOCUMENT_TOO_LARGE)
    val format = formatOf(bytes)
    if (format == DocumentFormat.DOCX) return PreparedUpload(fileName, format, bytes, null)
    return PreparedUpload(fileName, format, convertPdf(bytes), bytes)
  }

  private fun convertPdf(pdf: ByteArray): ByteArray {
    val conversion = pdfConversionExecutor.submit<ByteArray> { PdfToDocxConverter.convert(pdf.inputStream()) }
    try {
      return conversion.get(PDF_CONVERSION_TIMEOUT_SECONDS, TimeUnit.SECONDS)
    } catch (e: TimeoutException) {
      conversion.cancel(true)
      throw BadRequestException(Message.DOCUMENT_CONVERSION_TIMEOUT)
    } catch (e: ExecutionException) {
      val cause = e.cause
      if (cause is PdfConversionException) throw BadRequestException(pdfConversionMessage(cause.reason))
      logger.info("Cannot convert uploaded PDF", cause)
      throw BadRequestException(Message.INVALID_DOCUMENT)
    }
  }

  private fun pdfConversionMessage(reason: PdfConversionException.Reason): Message =
    when (reason) {
      PdfConversionException.Reason.INVALID_PDF -> Message.INVALID_DOCUMENT
      PdfConversionException.Reason.ENCRYPTED -> Message.DOCUMENT_ENCRYPTED
      PdfConversionException.Reason.NO_TEXT_LAYER -> Message.PDF_HAS_NO_TEXT_LAYER
      PdfConversionException.Reason.TOO_LARGE -> Message.DOCUMENT_TOO_LARGE
    }

  @Transactional
  fun upload(
    projectId: Long,
    upload: PreparedUpload,
    replacedDocumentId: Long? = null,
  ): Document {
    val project = projectService.get(projectId)
    if (project.type != ProjectType.DOCUMENTS) throw BadRequestException(Message.PROJECT_IS_NOT_DOCUMENTS_PROJECT)
    val segments = segment(upload.docx)
    val baseLanguage = project.baseLanguage ?: throw IllegalStateException("Project has no base language")
    securityService.checkLanguageTranslatePermissionsByTag(setOf(baseLanguage.tag), projectId, null)

    val storedFileName = storeFile(projectId, upload.docx, "docx")
    val sourceFileName = upload.pdf?.let { storeFile(projectId, it, "pdf") }

    val existing =
      replacedDocumentId?.let { get(projectId, it) }
        ?: documentRepository.findByProjectIdAndName(projectId, upload.name)
    if (existing != null) {
      securityService.checkProjectPermission(projectId, Scope.KEYS_DELETE)
      securityService.checkLanguageTranslatePermissionsByTag(project.languages.map { it.tag }.toSet(), projectId, null)
      return reupload(existing, segments, storedFileName, sourceFileName, project, baseLanguage)
    }

    val document =
      documentRepository.save(
        Document(project, upload.name, upload.format, 1, storedFileName, sourceFileName),
      )
    val keys = createKeys(project, document, segments, baseLanguage)
    documentSegmentRepository.saveAll(segments.zip(keys) { segment, key -> segment.toEntity(document, key) })
    return document
  }

  /**
   * Keeps the key of every paragraph whose source text did not change. A changed paragraph gets a new key; when the
   * paragraph at the same position in the old version is gone, its translations move to the new key as outdated.
   */
  private fun reupload(
    document: Document,
    segments: List<DocxSegment>,
    storedFileName: String,
    sourceFileName: String?,
    project: Project,
    baseLanguage: Language,
  ): Document {
    val oldSegments = documentSegmentRepository.findAllByDocumentIdOrderByPosition(document.id)
    val baseTexts =
      translationRepository
        .findAllWithKeyAndLanguageByKeyIdInAndLanguageIdIn(oldSegments.map { it.key.id }, listOf(baseLanguage.id))
        .associate { it.key.id to it.text }
    val unusedByText = oldSegments.groupByTo(mutableMapOf()) { baseTexts[it.key.id] }
    val reusedKeys = segments.map { unusedByText[it.text]?.removeFirstOrNull()?.key }
    val reusedKeyIds = reusedKeys.mapNotNull { it?.id }.toSet()
    val oldKeysByPosition = oldSegments.associate { it.position to it.key }
    val oldFiles = listOfNotNull(document.storedFileName, document.sourceFileName.takeIf { sourceFileName != null })

    documentSegmentRepository.deleteAll(oldSegments)
    documentSegmentRepository.flush()
    document.version++
    document.storedFileName = storedFileName
    if (sourceFileName != null) {
      document.sourceFileName = sourceFileName
      document.format = DocumentFormat.PDF
    }
    documentRepository.save(document)

    val changedSegments = segments.filterIndexed { index, _ -> reusedKeys[index] == null }
    val newKeys = createKeys(project, document, changedSegments, baseLanguage).iterator()
    val keys = reusedKeys.map { it ?: newKeys.next() }
    val newKeysByOldKeyId =
      segments.indices
        .filter { reusedKeys[it] == null }
        .mapNotNull { index ->
          val oldKey = oldKeysByPosition[segments[index].position]?.takeIf { it.id !in reusedKeyIds }
          oldKey?.let { it.id to keys[index] }
        }.toMap()
    copyAsOutdated(newKeysByOldKeyId, project, baseLanguage)
    documentSegmentRepository.saveAll(segments.zip(keys) { segment, key -> segment.toEntity(document, key) })

    val unusedKeyIds = oldSegments.map { it.key.id }.filter { it !in reusedKeyIds }
    if (unusedKeyIds.isNotEmpty()) keyService.hardDeleteMultiple(unusedKeyIds)
    oldFiles.forEach { deleteFileAfterCompletion(it, onlyOnRollback = false) }
    return document
  }

  @Transactional
  fun delete(
    projectId: Long,
    documentId: Long,
  ) {
    val document = get(projectId, documentId)
    val segments = documentSegmentRepository.findAllByDocumentIdOrderByPosition(document.id)
    val keyIds = segments.map { it.key.id }
    documentSegmentRepository.deleteAll(segments)
    documentRepository.delete(document)
    if (keyIds.isNotEmpty()) keyService.hardDeleteMultiple(keyIds)
    listOfNotNull(document.storedFileName, document.sourceFileName).forEach {
      deleteFileAfterCompletion(it, onlyOnRollback = false)
    }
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
    val row = documentSegmentRepository.getTranslationRevision(document.id, language.id).first()
    val lastChange = (row[1] as java.util.Date?)?.time
    return "${document.id}:${document.version}:${language.tag}:${row[0]}:$lastChange"
  }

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
    val sizes =
      documentSegmentRepository
        .getSizes(documentIds, baseLanguageId)
        .associate { (it[0] as Long) to ((it[1] as Long).toInt() to (it[2] as Number).toInt()) }
    val counts =
      documentSegmentRepository.getStateCounts(documentIds).groupBy { it[0] as Long }

    return documentIds.associateWith { documentId ->
      val (segmentCount, wordCount) = sizes[documentId] ?: (0 to 0)
      val documentCounts = counts[documentId] ?: emptyList()
      val stateCounts =
        languages.associate { language ->
          val byState =
            documentCounts
              .filter { it[1] == language.tag }
              .associate { (it[2] as TranslationState) to (it[3] as Long).toInt() }
          language.tag to byState + (TranslationState.UNTRANSLATED to segmentCount - byState.values.sum())
        }
      Stats(segmentCount, wordCount, stateCounts)
    }
  }

  // No query may run between these saves: each one auto-flushes the whole session, quadratic in the paragraph count
  private fun createKeys(
    project: Project,
    document: Document,
    segments: List<DocxSegment>,
    baseLanguage: Language,
  ): List<Key> {
    val branch = branchService.getActiveOrDefault(project.id, null)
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

  private fun newTranslation(
    key: Key,
    language: Language,
    text: String?,
  ) = Translation(text).also {
    it.key = key
    it.language = language
  }

  private fun keyName(
    document: Document,
    segment: DocxSegment,
  ): String {
    val source = "${document.id}:${document.version}:${segment.position}:${segment.text}"
    val hash = MessageDigest.getInstance("SHA-256").digest(source.toByteArray())
    return "doc_" + hash.joinToString("") { "%02x".format(it) }.take(12)
  }

  private fun formatOf(bytes: ByteArray): DocumentFormat {
    if (bytes.startsWith(ZIP_MAGIC)) return DocumentFormat.DOCX
    // the PDF spec allows junk before the header within the first 1024 bytes
    val head = String(bytes, 0, minOf(bytes.size, 1024), Charsets.ISO_8859_1)
    if (head.contains("%PDF-")) return DocumentFormat.PDF
    throw BadRequestException(Message.UNSUPPORTED_DOCUMENT_FORMAT)
  }

  private fun ByteArray.startsWith(prefix: ByteArray): Boolean =
    size >= prefix.size && prefix.indices.all { this[it] == prefix[it] }

  // encrypted files fail to open and end up as INVALID_DOCUMENT
  private fun segment(bytes: ByteArray): List<DocxSegment> {
    if (uncompressedSizeExceeds(bytes, MAX_UNCOMPRESSED_SIZE)) throw BadRequestException(Message.DOCUMENT_TOO_LARGE)
    val segments =
      try {
        DocxSegmenter.segment(bytes.inputStream())
      } catch (e: Exception) {
        logger.info("Cannot read uploaded document", e)
        throw BadRequestException(Message.INVALID_DOCUMENT)
      }
    if (segments.isEmpty()) throw BadRequestException(Message.DOCUMENT_HAS_NO_TEXT)
    if (segments.size > MAX_SEGMENTS) throw BadRequestException(Message.DOCUMENT_HAS_TOO_MANY_SEGMENTS)
    return segments
  }

  // POI holds every inflated entry in memory, so a small zip of many highly compressed entries exhausts the heap
  private fun uncompressedSizeExceeds(
    zip: ByteArray,
    limit: Long,
  ): Boolean {
    var total = 0L
    val buffer = ByteArray(64 * 1024)
    try {
      ZipInputStream(zip.inputStream()).use { stream ->
        while (stream.nextEntry != null) {
          while (true) {
            val read = stream.read(buffer)
            if (read < 0) break
            total += read
            if (total > limit) return true
          }
        }
      }
    } catch (e: IOException) {
      return false
    }
    return false
  }

  private fun DocxSegment.toEntity(
    document: Document,
    key: Key,
  ) = DocumentSegment(document, key, position, blockType, inlineCodes)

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
