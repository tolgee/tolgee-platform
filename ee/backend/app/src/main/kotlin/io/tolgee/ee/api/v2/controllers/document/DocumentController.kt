package io.tolgee.ee.api.v2.controllers.document

import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.Parameter
import io.swagger.v3.oas.annotations.tags.Tag
import io.tolgee.activity.RequestActivity
import io.tolgee.activity.data.ActivityType
import io.tolgee.batch.BatchJobService
import io.tolgee.constants.Feature
import io.tolgee.constants.Message
import io.tolgee.ee.api.v2.hateoas.assemblers.document.DocumentModelAssembler
import io.tolgee.ee.api.v2.hateoas.model.document.DocumentModel
import io.tolgee.ee.api.v2.hateoas.model.document.DocumentPreviewModel
import io.tolgee.ee.api.v2.hateoas.model.document.PreviewPageModel
import io.tolgee.ee.api.v2.hateoas.model.document.SegmentBoxModel
import io.tolgee.ee.data.document.DocumentAiTranslateRequest
import io.tolgee.ee.data.document.DocumentSettings
import io.tolgee.ee.service.document.DocumentAiTranslationServiceEeImpl
import io.tolgee.ee.service.document.DocumentPreviewService
import io.tolgee.ee.service.document.DocumentService
import io.tolgee.ee.service.document.DocumentUploadPreparer
import io.tolgee.exceptions.BadRequestException
import io.tolgee.exceptions.LlmProviderNotFoundException
import io.tolgee.exceptions.PermissionException
import io.tolgee.hateoas.batch.BatchJobModel
import io.tolgee.hateoas.batch.BatchJobModelAssembler
import io.tolgee.model.document.Document
import io.tolgee.model.document.DocumentFormat
import io.tolgee.model.enums.Scope
import io.tolgee.openApiDocs.OpenApiUnstableOperationExtension
import io.tolgee.security.ProjectHolder
import io.tolgee.security.authentication.AllowApiAccess
import io.tolgee.security.authentication.ReadOnlyOperation
import io.tolgee.security.authorization.RequiresFeatures
import io.tolgee.security.authorization.RequiresProjectPermissions
import io.tolgee.service.security.SecurityService
import jakarta.validation.Valid
import org.springdoc.core.annotations.ParameterObject
import org.springframework.data.domain.Pageable
import org.springframework.data.web.PagedResourcesAssembler
import org.springframework.hateoas.PagedModel
import org.springframework.http.ContentDisposition
import org.springframework.http.HttpHeaders
import org.springframework.http.MediaType
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.CrossOrigin
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.multipart.MultipartFile
import java.io.ByteArrayOutputStream
import java.net.URLEncoder
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@RestController
@CrossOrigin(origins = ["*"])
@RequestMapping("/v2/projects/{projectId:[0-9]+}/documents")
@OpenApiUnstableOperationExtension
@Tag(name = "Documents")
class DocumentController(
  private val projectHolder: ProjectHolder,
  private val documentService: DocumentService,
  private val documentUploadPreparer: DocumentUploadPreparer,
  private val documentAiTranslationService: DocumentAiTranslationServiceEeImpl,
  private val documentPreviewService: DocumentPreviewService,
  private val documentModelAssembler: DocumentModelAssembler,
  private val pagedAssembler: PagedResourcesAssembler<Pair<Document, DocumentService.Stats?>>,
  private val securityService: SecurityService,
  private val batchJobService: BatchJobService,
  private val batchJobModelAssembler: BatchJobModelAssembler,
) {
  companion object {
    private const val DOCX_MEDIA_TYPE = "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
  }

  @PostMapping("", consumes = [MediaType.MULTIPART_FORM_DATA_VALUE])
  @Operation(
    summary = "Upload a document",
    description =
      "Creates a document with a key per paragraph. A file with the name of an existing document " +
        "replaces it as a new version: unchanged paragraphs keep their translations.",
  )
  @RequiresProjectPermissions([Scope.KEYS_CREATE])
  @AllowApiAccess
  @RequiresFeatures(Feature.DOCUMENT_TRANSLATION)
  @RequestActivity(ActivityType.DOCUMENT_UPLOAD)
  fun uploadDocument(
    @RequestParam("file") file: MultipartFile,
    @Parameter(description = "Document to replace with a new version; its name is kept")
    @RequestParam("documentId", required = false)
    documentId: Long?,
    @Parameter(
      description =
        "Start AI translation of the empty paragraphs after the upload; the project's document settings when omitted",
    )
    @RequestParam("autoTranslate", required = false)
    autoTranslate: Boolean?,
    @Parameter(
      description = "Languages for the AI translation after the upload; the project's document settings when omitted",
    )
    @RequestParam("autoTranslateLanguageTags", required = false)
    autoTranslateLanguageTags: List<String>?,
  ): DocumentModel {
    val name =
      file.originalFilename?.substringAfterLast('/')?.takeIf { it.isNotBlank() }
        ?: throw BadRequestException(Message.UNSUPPORTED_DOCUMENT_FORMAT)
    if (file.size > DocumentUploadPreparer.MAX_FILE_SIZE) throw BadRequestException(Message.DOCUMENT_TOO_LARGE)
    val languageTags =
      documentAiTranslationService.autoTranslateLanguageTags(
        projectHolder.projectEntity,
        autoTranslate,
        autoTranslateLanguageTags,
      )
    val prepared = documentUploadPreparer.prepare(projectHolder.project, name, file.bytes)
    val document = documentService.upload(projectHolder.project.id, prepared, documentId)
    return toModel(document).apply { aiTranslationJob = startAutoTranslation(document.id, languageTags) }
  }

  private fun startAutoTranslation(
    documentId: Long,
    languageTags: List<String>,
  ): BatchJobModel? {
    if (languageTags.isEmpty()) return null
    return try {
      securityService.checkProjectPermission(projectHolder.project.id, Scope.BATCH_MACHINE_TRANSLATE)
      val job =
        documentAiTranslationService.start(
          projectHolder.projectEntity,
          documentId,
          DocumentAiTranslateRequest(languageTags),
        )
      batchJobModelAssembler.toModel(batchJobService.getView(job))
    } catch (_: PermissionException) {
      null
    } catch (_: LlmProviderNotFoundException) {
      null
    }
  }

  @GetMapping("/settings")
  @Operation(summary = "Get the document settings of the project")
  @ReadOnlyOperation
  @RequiresProjectPermissions([Scope.KEYS_VIEW])
  @AllowApiAccess
  @RequiresFeatures(Feature.DOCUMENT_TRANSLATION)
  fun getDocumentSettings(): DocumentSettings = documentAiTranslationService.getSettings(projectHolder.projectEntity)

  @PutMapping("/settings")
  @Operation(summary = "Set the document settings of the project")
  @RequiresProjectPermissions([Scope.PROJECT_EDIT])
  @AllowApiAccess
  @RequiresFeatures(Feature.DOCUMENT_TRANSLATION)
  fun setDocumentSettings(
    @RequestBody settings: DocumentSettings,
  ): DocumentSettings = documentAiTranslationService.updateSettings(projectHolder.project.id, settings)

  @GetMapping("")
  @Operation(summary = "List documents")
  @ReadOnlyOperation
  @RequiresProjectPermissions([Scope.KEYS_VIEW])
  @AllowApiAccess
  @RequiresFeatures(Feature.DOCUMENT_TRANSLATION)
  fun listDocuments(
    @ParameterObject pageable: Pageable,
  ): PagedModel<DocumentModel> {
    val projectId = projectHolder.project.id
    val page = documentService.list(projectId, pageable)
    val stats = documentService.getStats(projectId, page.content.map { it.id })
    return pagedAssembler.toModel(page.map { it to stats[it.id] }, documentModelAssembler)
  }

  @GetMapping("/{documentId:[0-9]+}")
  @Operation(summary = "Get a document")
  @ReadOnlyOperation
  @RequiresProjectPermissions([Scope.KEYS_VIEW])
  @AllowApiAccess
  @RequiresFeatures(Feature.DOCUMENT_TRANSLATION)
  fun getDocument(
    @PathVariable documentId: Long,
  ): DocumentModel = toModel(documentService.get(projectHolder.project.id, documentId))

  @DeleteMapping("/{documentId:[0-9]+}")
  @Operation(summary = "Delete a document", description = "Its keys move to the trash.")
  @RequiresProjectPermissions([Scope.KEYS_DELETE])
  @AllowApiAccess
  @RequiresFeatures(Feature.DOCUMENT_TRANSLATION)
  @RequestActivity(ActivityType.DOCUMENT_DELETE)
  fun deleteDocument(
    @PathVariable documentId: Long,
  ) {
    documentService.delete(projectHolder.project.id, documentId)
  }

  @GetMapping("/{documentId:[0-9]+}/export")
  @Operation(
    summary = "Download a translated document",
    description = "Untranslated paragraphs keep the source text. PDF needs a configured document renderer.",
  )
  @ReadOnlyOperation
  @RequiresProjectPermissions([Scope.TRANSLATIONS_VIEW])
  @AllowApiAccess
  @RequiresFeatures(Feature.DOCUMENT_TRANSLATION)
  fun exportDocument(
    @PathVariable documentId: Long,
    @RequestParam languageTag: String,
    @RequestParam(defaultValue = "DOCX") format: DocumentFormat,
  ): ResponseEntity<ByteArray> {
    val projectId = projectHolder.project.id
    securityService.checkLanguageViewPermissionByTag(projectId, listOf(languageTag))
    val document = documentService.get(projectId, documentId)
    val baseName = document.name.substringBeforeLast('.')
    val mediaType =
      when (format) {
        DocumentFormat.DOCX -> DOCX_MEDIA_TYPE
        DocumentFormat.PDF -> "application/pdf"
      }
    return attachment(
      export(projectId, documentId, languageTag, format),
      mediaType,
      "${baseName}_$languageTag.${format.name.lowercase()}",
    )
  }

  @GetMapping("/export-zip")
  @Operation(
    summary = "Download translated documents as a ZIP",
    description =
      "One folder per language with each document in each format. " +
        "All documents of the project when no document is given.",
  )
  @ReadOnlyOperation
  @RequiresProjectPermissions([Scope.TRANSLATIONS_VIEW])
  @AllowApiAccess
  @RequiresFeatures(Feature.DOCUMENT_TRANSLATION)
  fun exportDocumentsZip(
    @RequestParam(required = false) documentIds: List<Long>?,
    @RequestParam languageTags: List<String>,
    @RequestParam(defaultValue = "DOCX") formats: List<DocumentFormat>,
  ): ResponseEntity<ByteArray> {
    val projectId = projectHolder.project.id
    securityService.checkLanguageViewPermissionByTag(projectId, languageTags)
    val documents =
      documentIds?.map { documentService.get(projectId, it) }
        ?: documentService.list(projectId, Pageable.unpaged()).content
    val usedNames = mutableSetOf<String>()
    // shortcut: built in memory and each PDF is rendered by Gotenberg one after another, so large PDF ZIPs are slow;
    // upgrade to a download prepared in the background when that hurts
    val zip =
      ByteArrayOutputStream().also { out ->
        ZipOutputStream(out).use { zipOut ->
          languageTags.distinct().forEach { languageTag ->
            documents.forEach { document ->
              formats.distinct().forEach { format ->
                val baseName = document.name.substringBeforeLast('.')
                val extension = format.name.lowercase()
                val name =
                  generateSequence(1) { it + 1 }
                    .map { n -> "$languageTag/$baseName${if (n > 1) " ($n)" else ""}.$extension" }
                    .first { usedNames.add(it) }
                zipOut.putNextEntry(ZipEntry(name))
                zipOut.write(export(projectId, document.id, languageTag, format))
                zipOut.closeEntry()
              }
            }
          }
        }
      }
    val zipName = documents.singleOrNull()?.name?.substringBeforeLast('.') ?: "documents"
    return attachment(zip.toByteArray(), "application/zip", "$zipName.zip")
  }

  private fun export(
    projectId: Long,
    documentId: Long,
    languageTag: String,
    format: DocumentFormat,
  ): ByteArray =
    when (format) {
      DocumentFormat.DOCX -> documentService.rebuild(projectId, documentId, languageTag).docx
      DocumentFormat.PDF -> documentPreviewService.exportPdf(projectId, documentId, languageTag)
    }

  private fun attachment(
    bytes: ByteArray,
    mediaType: String,
    fileName: String,
  ): ResponseEntity<ByteArray> {
    val headers =
      HttpHeaders().apply {
        contentType = MediaType.parseMediaType(mediaType)
        accessControlExposeHeaders = listOf("Content-Disposition")
        contentDisposition = ContentDisposition.attachment().filename(fileName, Charsets.UTF_8).build()
      }
    return ResponseEntity.ok().headers(headers).body(bytes)
  }

  @GetMapping("/{documentId:[0-9]+}/converted-docx")
  @Operation(
    summary = "Download the source DOCX of a document",
    description = "For a PDF document, the DOCX converted from it, which is what gets translated and exported.",
  )
  @ReadOnlyOperation
  @RequiresProjectPermissions([Scope.TRANSLATIONS_VIEW])
  @AllowApiAccess
  @RequiresFeatures(Feature.DOCUMENT_TRANSLATION)
  fun getConvertedDocx(
    @PathVariable documentId: Long,
  ): ResponseEntity<ByteArray> {
    val (document, docx) = documentService.getWorkingDocx(projectHolder.project.id, documentId)
    return attachment(docx, DOCX_MEDIA_TYPE, "${document.name.substringBeforeLast('.')}.docx")
  }

  @GetMapping("/{documentId:[0-9]+}/preview")
  @Operation(summary = "Get rendered pages of a translated document with the position of each segment")
  @ReadOnlyOperation
  @RequiresProjectPermissions([Scope.TRANSLATIONS_VIEW])
  @AllowApiAccess
  @RequiresFeatures(Feature.DOCUMENT_TRANSLATION)
  fun getDocumentPreview(
    @PathVariable documentId: Long,
    @RequestParam languageTag: String,
  ): DocumentPreviewModel {
    val projectId = projectHolder.project.id
    securityService.checkLanguageViewPermissionByTag(projectId, listOf(languageTag))
    val preview = documentPreviewService.preview(projectId, documentId, languageTag)
    return DocumentPreviewModel(
      pages =
        preview.pages.map {
          PreviewPageModel(
            index = it.index,
            width = it.width,
            height = it.height,
            imageUrl =
              "/v2/projects/$projectId/documents/$documentId/preview/pages/${it.index}.png" +
                "?languageTag=$languageTag&revision=${URLEncoder.encode(preview.revision, Charsets.UTF_8)}",
          )
        },
      segments =
        preview.boxes.map { (keyId, box) ->
          SegmentBoxModel(keyId, box.page, box.x, box.y, box.width, box.height)
        },
    )
  }

  @GetMapping("/{documentId:[0-9]+}/preview/pages/{pageIndex:[0-9]+}.png", produces = [MediaType.IMAGE_PNG_VALUE])
  @Operation(summary = "Get a rendered page of a translated document as PNG")
  @ReadOnlyOperation
  @RequiresProjectPermissions([Scope.TRANSLATIONS_VIEW])
  @AllowApiAccess
  @RequiresFeatures(Feature.DOCUMENT_TRANSLATION)
  fun getDocumentPreviewPage(
    @PathVariable documentId: Long,
    @PathVariable pageIndex: Int,
    @RequestParam languageTag: String,
  ): ResponseEntity<ByteArray> {
    val projectId = projectHolder.project.id
    securityService.checkLanguageViewPermissionByTag(projectId, listOf(languageTag))
    val png = documentPreviewService.pagePng(projectId, documentId, languageTag, pageIndex)
    return ResponseEntity.ok().contentType(MediaType.IMAGE_PNG).body(png)
  }

  @PostMapping("/{documentId:[0-9]+}/ai-translate")
  @Operation(
    summary = "Translate a document with AI",
    description =
      "Starts a batch job translating the paragraphs in document order, many per LLM request, " +
        "with the surrounding paragraphs as context. Reviewed translations are never changed.",
  )
  @RequiresProjectPermissions([Scope.BATCH_MACHINE_TRANSLATE])
  @AllowApiAccess
  @RequiresFeatures(Feature.DOCUMENT_TRANSLATION)
  fun aiTranslateDocument(
    @PathVariable documentId: Long,
    @RequestBody @Valid
    request: DocumentAiTranslateRequest,
  ): BatchJobModel {
    val job = documentAiTranslationService.start(projectHolder.projectEntity, documentId, request)
    return batchJobModelAssembler.toModel(batchJobService.getView(job))
  }

  private fun toModel(document: Document): DocumentModel {
    val stats = documentService.getStats(projectHolder.project.id, listOf(document.id))
    return documentModelAssembler.toModel(document to stats[document.id])
  }
}
