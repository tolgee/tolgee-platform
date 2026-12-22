package io.tolgee.ee.document

import io.tolgee.ProjectAuthControllerTest
import io.tolgee.constants.Feature
import io.tolgee.constants.Message
import io.tolgee.development.testDataBuilder.data.DocumentsTestData
import io.tolgee.dtos.request.LanguageRequest
import io.tolgee.dtos.request.project.CreateProjectRequest
import io.tolgee.ee.component.PublicEnabledFeaturesProvider
import io.tolgee.ee.service.document.DocumentExportService
import io.tolgee.ee.service.document.GotenbergClient
import io.tolgee.fixtures.andAssertThatJson
import io.tolgee.fixtures.andHasErrorMessage
import io.tolgee.fixtures.andIsBadRequest
import io.tolgee.fixtures.andIsForbidden
import io.tolgee.fixtures.andIsNotFound
import io.tolgee.fixtures.andIsOk
import io.tolgee.fixtures.node
import io.tolgee.fixtures.satisfies
import io.tolgee.model.document.DocumentFormat
import io.tolgee.model.document.ProjectType
import io.tolgee.repository.document.DocumentSegmentRepository
import io.tolgee.testing.annotations.ProjectJWTAuthTestMethod
import io.tolgee.testing.assert
import io.tolgee.util.executeInNewTransaction
import org.apache.pdfbox.Loader
import org.apache.pdfbox.pdmodel.PDDocument
import org.apache.pdfbox.pdmodel.PDPage
import org.apache.pdfbox.pdmodel.PDPageContentStream
import org.apache.pdfbox.pdmodel.encryption.AccessPermission
import org.apache.pdfbox.pdmodel.encryption.StandardProtectionPolicy
import org.apache.pdfbox.pdmodel.font.PDType1Font
import org.apache.pdfbox.pdmodel.font.Standard14Fonts
import org.apache.poi.xwpf.usermodel.XWPFDocument
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.clearInvocations
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.mock.web.MockMultipartFile
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.web.servlet.MvcResult
import org.springframework.test.web.servlet.ResultActions
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

class DocumentControllerTest : ProjectAuthControllerTest("/v2/projects/") {
  @Autowired
  private lateinit var enabledFeaturesProvider: PublicEnabledFeaturesProvider

  @Autowired
  private lateinit var documentSegmentRepository: DocumentSegmentRepository

  @Autowired
  private lateinit var documentExportService: DocumentExportService

  @MockitoBean
  @Autowired
  private lateinit var gotenbergClient: GotenbergClient

  lateinit var testData: DocumentsTestData

  @BeforeEach
  fun setup() {
    enabledFeaturesProvider.forceEnabled = setOf(Feature.DOCUMENT_TRANSLATION)
    testData = DocumentsTestData()
    projectSupplier = { testData.project }
  }

  @AfterEach
  fun cleanup() {
    testDataService.cleanTestData(testData.root)
    enabledFeaturesProvider.forceEnabled = null
  }

  private fun save() {
    testDataService.saveTestData(testData.root)
    userAccount = testData.user
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `upload creates keys in order with base translations`() {
    save()
    val documentId = upload("dpa.docx", "Data Processing Agreement", "The parties agree.", "Final clause.")
    performProjectAuthGet("translations?filterDocumentId=$documentId&languages=en").andIsOk.andAssertThatJson {
      node("_embedded.keys").isArray.hasSize(3)
      node("_embedded.keys[0].translations.en.text").isEqualTo("Data Processing Agreement")
      node("_embedded.keys[0].keyName").isString.matches("dpa\\.docx/p1-[0-9a-f]{6}")
      node("_embedded.keys[2].keyName").isString.matches("dpa\\.docx/p3-[0-9a-f]{6}")
      node("_embedded.keys[1].keyDescription").isEqualTo("paragraph")
      node("_embedded.keys[2].translations.en.text").isEqualTo("Final clause.")
    }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `lists documents with state counts`() {
    save()
    performProjectAuthGet("documents?sort=name").andIsOk.andAssertThatJson {
      node("_embedded.documents") {
        isArray.hasSize(2)
        node("[0].name").isEqualTo("agreement.docx")
        node("[0].format").isEqualTo("DOCX")
        node("[0].segmentCount").isEqualTo(3)
        node("[0].wordCount").isEqualTo(9)
        node("[0].stateCounts.en.TRANSLATED").isEqualTo(3)
        node("[0].stateCounts.cs.UNTRANSLATED").isEqualTo(3)
      }
    }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `re-upload of identical file keeps keys and translations`() {
    save()
    val documentId = upload("dpa.docx", "First.", "Second.")
    val keyIds = segmentKeyIds(documentId)
    translate(keyIds[0], "První.")

    uploadRaw("dpa.docx", docx("First.", "Second.")).andIsOk.andAssertThatJson {
      node("version").isEqualTo(2)
      node("stateCounts.cs.TRANSLATED").isEqualTo(1)
    }

    segmentKeyIds(documentId).assert.isEqualTo(keyIds)
    performProjectAuthGet("translations?filterDocumentId=$documentId&languages=cs").andIsOk.andAssertThatJson {
      node("_embedded.keys[0].translations.cs.text").isEqualTo("První.")
      node("_embedded.keys[0].translations.cs.outdated").isEqualTo(false)
    }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `re-upload needs the permission to delete keys`() {
    save()
    upload("dpa.docx", "First.")
    userAccount = testData.keysCreator
    uploadRaw("dpa.docx", docx("Changed.")).andIsForbidden
    uploadRaw("new.docx", docx("First.")).andIsOk
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `source DOCX needs the permission to view translations`() {
    save()
    val documentId = upload("dpa.docx", "First.")
    userAccount = testData.keysViewer
    performProjectAuthGet("documents/$documentId/converted-docx").andIsForbidden
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `re-upload with changed paragraph copies translations as outdated`() {
    save()
    val documentId = upload("dpa.docx", "First.", "Second.", "Third.")
    val oldKeyIds = segmentKeyIds(documentId)
    oldKeyIds.zip(listOf("První.", "Druhý.", "Třetí.")).forEach { (keyId, text) -> translate(keyId, text) }

    upload("dpa.docx", "First.", "Second changed.", "Third.")

    val newKeyIds = segmentKeyIds(documentId)
    newKeyIds[0].assert.isEqualTo(oldKeyIds[0])
    newKeyIds[2].assert.isEqualTo(oldKeyIds[2])
    newKeyIds[1].assert.isNotEqualTo(oldKeyIds[1])
    trashedKeyIds(oldKeyIds).assert.containsExactly(oldKeyIds[1])
    performProjectAuthGet("translations?filterDocumentId=$documentId&languages=en&languages=cs")
      .andIsOk
      .andAssertThatJson {
        node("_embedded.keys[1].translations.en.text").isEqualTo("Second changed.")
        node("_embedded.keys[1].translations.cs.text").isEqualTo("Druhý.")
        node("_embedded.keys[1].translations.cs.outdated").isEqualTo(true)
        node("_embedded.keys[2].translations.cs.outdated").isEqualTo(false)
      }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `exports translated DOCX`() {
    save()
    val documentId = upload("dpa.docx", "First.", "Second.")
    translate(segmentKeyIds(documentId)[1], "Druhý.")

    val result =
      performProjectAuthGet("documents/$documentId/export?languageTag=cs&format=DOCX").andIsOk.andReturn()

    result.response
      .getHeader("Content-Disposition")!!
      .assert
      .contains("dpa_cs.docx")
    XWPFDocument(result.response.contentAsByteArray.inputStream()).use { doc ->
      doc.paragraphs
        .map { it.text }
        .assert
        .containsExactly("First.", "Druhý.")
    }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `exports documents and languages as a ZIP with a folder per language`() {
    save()
    val dpaId = upload("dpa.docx", "First.", "Second.")
    val ndaId = upload("nda.docx", "Secret.")
    translate(segmentKeyIds(dpaId)[1], "Druhý.")

    val result =
      exportZip("documentIds=$dpaId&documentIds=$ndaId&documentIds=$dpaId&languageTags=en&languageTags=cs&formats=DOCX")

    result.response
      .getHeader("Content-Disposition")!!
      .assert
      .contains("documents.zip")
    val entries = unzip(result.response.contentAsByteArray)
    entries.keys.assert.containsExactlyInAnyOrder("en/dpa.docx", "cs/dpa.docx", "en/nda.docx", "cs/nda.docx")
    XWPFDocument(entries["cs/dpa.docx"]!!.inputStream()).use { doc ->
      doc.paragraphs
        .map { it.text }
        .assert
        .containsExactly("First.", "Druhý.")
    }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `ZIP of one document is named after it`() {
    save()
    val documentId = upload("dpa.docx", "First.")
    exportZip("documentIds=$documentId&languageTags=cs&formats=DOCX")
      .response
      .getHeader("Content-Disposition")!!
      .assert
      .contains("dpa.zip")
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `ZIP renames entries whose names collide, also by case`() {
    save()
    val ids =
      listOf(
        upload("dpa.docx", "First."),
        idOf(uploadRaw("dpa.pdf", pdf("Data Processing Agreement"))),
        upload("DPA.docx", "Third."),
      )

    val query = ids.joinToString("&") { "documentIds=$it" } + "&languageTags=cs&formats=DOCX"
    val names = unzip(exportZip(query).response.contentAsByteArray).keys
    names.assert.hasSize(3)
    names.assert.contains("cs/dpa.docx")
    names.map { it.lowercase() }.assert.contains("cs/dpa (2).docx", "cs/dpa (3).docx")
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `ZIP entry names cannot leave their language folder`() {
    save()
    val id = idOf(uploadRaw("..\\..\\evil\u0001.docx", docx("Text.")))

    unzip(exportZip("documentIds=$id&languageTags=cs&formats=DOCX").response.contentAsByteArray)
      .keys
      .assert
      .containsExactly("cs/____evil_.docx")
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `ZIP export rejects more entries than the limit`() {
    org.junit.jupiter.api
      .assertThrows<io.tolgee.exceptions.BadRequestException> {
        documentExportService.checkZipExport(
          DocumentExportService.MAX_ZIP_ENTRIES + 1,
          setOf("cs"),
          setOf(DocumentFormat.DOCX),
        )
      }.message.assert
      .startsWith(Message.DOCUMENT_EXPORT_TOO_LARGE.code)
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `ZIP export rejects more PDF entries than the PDF limit`() {
    save()
    val ids = (1..DocumentExportService.MAX_ZIP_PDF_ENTRIES + 1).joinToString("&") { "documentIds=$it" }

    performProjectAuthGet("documents/export-zip?$ids&languageTags=cs&formats=PDF")
      .andIsBadRequest
      .andHasErrorMessage(Message.DOCUMENT_EXPORT_TOO_LARGE)
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `download all without documentIds enforces the PDF entry limit`() {
    save()
    val languageTags = listOf("en", "cs")
    val existingDocuments = 2
    val documentsOverLimit = DocumentExportService.MAX_ZIP_PDF_ENTRIES / languageTags.size + 1
    (existingDocuments + 1..documentsOverLimit).forEach { upload("doc$it.docx", "Text $it.") }

    val tags = languageTags.joinToString("&") { "languageTags=$it" }
    performProjectAuthGet("documents/export-zip?$tags&formats=PDF")
      .andIsBadRequest
      .andHasErrorMessage(Message.DOCUMENT_EXPORT_TOO_LARGE)
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `the PDF entry limit does not apply to DOCX-only ZIPs`() {
    save()
    val ids =
      (1..DocumentExportService.MAX_ZIP_PDF_ENTRIES + 1).joinToString("&") {
        "documentIds=${upload("doc$it.docx", "Text $it.")}"
      }

    unzip(exportZip("$ids&languageTags=cs&formats=DOCX").response.contentAsByteArray)
      .assert
      .hasSize(DocumentExportService.MAX_ZIP_PDF_ENTRIES + 1)
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `ZIP export returns 404 for an unknown language before streaming`() {
    save()
    val documentId = upload("dpa.docx", "First.")

    performProjectAuthGet("documents/export-zip?documentIds=$documentId&languageTags=cs&languageTags=xx-unknown")
      .andIsNotFound
      .andHasErrorMessage(Message.LANGUAGE_NOT_FOUND)
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `ZIP export returns 404 when a document is missing`() {
    save()
    val documentId = upload("dpa.docx", "First.")

    performProjectAuthGet("documents/export-zip?documentIds=$documentId&documentIds=999999&languageTags=cs")
      .andIsNotFound
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `ZIP export needs the permission to view each language`() {
    save()
    val documentId = upload("dpa.docx", "First.")
    userAccount = testData.englishViewer
    exportZip("documentIds=$documentId&languageTags=en&formats=DOCX")
    performProjectAuthGet("documents/export-zip?documentIds=$documentId&languageTags=en&languageTags=cs&formats=DOCX")
      .andIsForbidden
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `PDF export needs a renderer`() {
    save()
    val documentId = upload("dpa.docx", "First.")
    whenever(gotenbergClient.convertDocxToPdf(any()))
      .thenThrow(io.tolgee.exceptions.BadRequestException(Message.DOCUMENT_RENDERING_NOT_CONFIGURED))

    performProjectAuthGet("documents/$documentId/export?languageTag=cs&format=PDF")
      .andIsBadRequest
      .andHasErrorMessage(Message.DOCUMENT_RENDERING_NOT_CONFIGURED)
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `preview returns pages and segment boxes`() {
    save()
    val documentId = upload("dpa.docx", "Data Processing Agreement", "The parties agree.")
    val keyIds = segmentKeyIds(documentId)
    whenever(gotenbergClient.convertDocxToPdf(any())).thenReturn(pdf("Data Processing Agreement", "The parties agree."))
    clearInvocations(gotenbergClient)

    fun imageUrl(): String {
      var url = ""
      performProjectAuthGet("documents/$documentId/preview?languageTag=cs").andIsOk.andAssertThatJson {
        node("pages[0].imageUrl").isString.contains("/preview/pages/0.png?languageTag=cs&revision=").satisfies {
          url = it.toString()
        }
      }
      return url
    }
    performProjectAuthGet("documents/$documentId/preview?languageTag=cs").andIsOk.andAssertThatJson {
      node("pages").isArray.hasSize(1)
      node("segments").isArray.hasSize(2)
      node("segments[1].keyId").isEqualTo(keyIds[1])
      node("segments[1].page").isEqualTo(0)
    }
    val firstUrl = imageUrl()
    imageUrl().assert.isEqualTo(firstUrl)
    performProjectAuthGet("documents/$documentId/preview/pages/0.png?languageTag=cs").andIsOk
    performProjectAuthGet("documents/$documentId/preview/pages/1.png?languageTag=cs").andIsNotFound
    verify(gotenbergClient, times(1)).convertDocxToPdf(any())

    translate(keyIds[0], "Smlouva o zpracování osobních údajů")
    performProjectAuthGet("documents/$documentId/preview/pages/0.png?languageTag=cs").andIsOk
    verify(gotenbergClient, times(2)).convertDocxToPdf(any())
    imageUrl().assert.isNotEqualTo(firstUrl)
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `delete removes the document and its keys`() {
    save()
    val documentId = upload("dpa.docx", "First.")
    val keyIds = segmentKeyIds(documentId)

    performProjectAuthDelete("documents/$documentId").andIsOk

    performProjectAuthGet("documents/$documentId").andIsNotFound
    trashedKeyIds(keyIds).assert.containsExactlyInAnyOrderElementsOf(keyIds)
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `upload, replace and delete are in the project history under the document name`() {
    save()
    val documentId = upload("dpa.docx", "First.")
    upload("dpa.docx", "Changed.")
    performProjectAuthDelete("documents/$documentId").andIsOk

    performProjectAuthGet("activity").andIsOk.andAssertThatJson {
      node("_embedded.activities").isArray.hasSize(3)
      node("_embedded.activities[0].type").isEqualTo("DOCUMENT_UPLOAD")
      node("_embedded.activities[0].modifiedEntities.Document[0].modifications.name.new").isEqualTo("dpa.docx")
      node("_embedded.activities[0].modifiedEntities.Key").isAbsent()
      node("_embedded.activities[1].type").isEqualTo("DOCUMENT_REPLACE")
      node("_embedded.activities[1].modifiedEntities.Document[0].description.name").isEqualTo("dpa.docx")
      node("_embedded.activities[1].modifiedEntities.Document[0].modifications.version.new").isEqualTo(2)
      node("_embedded.activities[2].type").isEqualTo("DOCUMENT_DELETE")
      node("_embedded.activities[2].modifiedEntities.Document[0].modifications.name.old").isEqualTo("dpa.docx")
    }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `upload, replace and delete need the permission to modify a protected branch`() {
    testData.addProtectedDefaultBranch()
    save()
    userAccount = testData.documentEditor
    enabledFeaturesProvider.forceEnabled = setOf(Feature.DOCUMENT_TRANSLATION, Feature.BRANCHING)

    uploadRaw("new.docx", docx("First.")).andIsForbidden
    uploadRaw("agreement.docx", docx("Changed.")).andIsForbidden
    performProjectAuthDelete("documents/${testData.document.id}").andIsForbidden
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `re-upload keeps each of two identical paragraphs on its own key`() {
    save()
    val documentId = upload("form.docx", "Signature:", "Name", "Signature:")
    val keyIds = segmentKeyIds(documentId)
    translate(keyIds[0], "Podpis zaměstnance:")
    translate(keyIds[2], "Podpis zaměstnavatele:")

    upload("form.docx", "Signature:", "Name", "Signature:")

    segmentKeyIds(documentId).assert.isEqualTo(keyIds)
    performProjectAuthGet("translations?filterDocumentId=$documentId&languages=cs").andIsOk.andAssertThatJson {
      node("_embedded.keys[0].translations.cs.text").isEqualTo("Podpis zaměstnance:")
      node("_embedded.keys[2].translations.cs.text").isEqualTo("Podpis zaměstnavatele:")
    }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `re-upload with shifted paragraphs copies outdated translations only by position`() {
    save()
    val documentId = upload("dpa.docx", "A.", "B.", "C.", "D.")
    val oldKeyIds = segmentKeyIds(documentId)
    oldKeyIds.zip(listOf("CS A.", "CS B.", "CS C.", "CS D.")).forEach { (keyId, text) -> translate(keyId, text) }

    upload("dpa.docx", "New.", "A.", "C changed.", "D.")

    val newKeyIds = segmentKeyIds(documentId)
    newKeyIds[1].assert.isEqualTo(oldKeyIds[0])
    newKeyIds[3].assert.isEqualTo(oldKeyIds[3])
    trashedKeyIds(oldKeyIds).assert.containsExactlyInAnyOrder(oldKeyIds[1], oldKeyIds[2])
    performProjectAuthGet("translations?filterDocumentId=$documentId&languages=cs").andIsOk.andAssertThatJson {
      node("_embedded.keys[0].translations.cs.text").isNull()
      node("_embedded.keys[2].translations.cs.text").isEqualTo("CS C.")
      node("_embedded.keys[2].translations.cs.outdated").isEqualTo(true)
    }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `rejects unsupported and broken files`() {
    save()
    uploadRaw("notes.txt", "hello".toByteArray())
      .andIsBadRequest
      .andHasErrorMessage(Message.UNSUPPORTED_DOCUMENT_FORMAT)
    uploadRaw("broken.docx", byteArrayOf(0x50, 0x4B, 0x03, 0x04) + "not a zip".toByteArray())
      .andIsBadRequest
      .andHasErrorMessage(Message.INVALID_DOCUMENT)
    uploadRaw("empty.docx", docx())
      .andIsBadRequest
      .andHasErrorMessage(Message.DOCUMENT_HAS_NO_TEXT)
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `rejects DOCX that inflates beyond the limit`() {
    save()
    val zeros = ByteArray(1024 * 1024)
    val bomb =
      ByteArrayOutputStream().also { out ->
        ZipOutputStream(out).use { zip ->
          repeat(3) { index ->
            zip.putNextEntry(ZipEntry("word/media/padding$index.bin"))
            repeat(80) { zip.write(zeros) }
            zip.closeEntry()
          }
        }
      }
    uploadRaw("bomb.docx", bomb.toByteArray())
      .andIsBadRequest
      .andHasErrorMessage(Message.DOCUMENT_TOO_LARGE)
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `rejects upload to strings project`() {
    testData.asStringsProject()
    save()
    uploadRaw("dpa.docx", docx("First."))
      .andIsBadRequest
      .andHasErrorMessage(Message.PROJECT_IS_NOT_DOCUMENTS_PROJECT)
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `is hidden without the feature`() {
    save()
    enabledFeaturesProvider.forceEnabled = emptySet()
    performProjectAuthGet("documents").andIsNotFound
    uploadRaw("dpa.docx", docx("First.")).andIsNotFound
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `uploads PDF through DOCX conversion`() {
    save()
    var documentId = 0L
    uploadRaw("contract.pdf", pdf("Data Processing Agreement", "The parties agree on the terms."))
      .andIsOk
      .andAssertThatJson {
        node("format").isEqualTo("PDF")
        node("id").asNumber().satisfies { documentId = it.toLong() }
      }
    performProjectAuthGet("translations?filterDocumentId=$documentId&languages=en").andIsOk.andAssertThatJson {
      node("_embedded.keys[0].translations.en.text").isString.contains("Data Processing Agreement")
    }

    val converted = performProjectAuthGet("documents/$documentId/converted-docx").andIsOk.andReturn()

    converted.response
      .getHeader("Content-Disposition")!!
      .assert
      .contains("contract.docx")
    XWPFDocument(converted.response.contentAsByteArray.inputStream()).use { doc ->
      doc.paragraphs
        .joinToString(" ") { it.text }
        .assert
        .contains("The parties agree on the terms.")
    }
    performProjectAuthGet("documents/$documentId/export?languageTag=cs&format=DOCX").andIsOk
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `replaces the converted DOCX of a PDF document by id`() {
    save()
    var documentId = 0L
    uploadRaw("contract.pdf", pdf("Data Processing Agreement", "The parties agree."))
      .andIsOk
      .andAssertThatJson { node("id").asNumber().satisfies { documentId = it.toLong() } }
    val firstKeyId = segmentKeyIds(documentId).first()
    translate(firstKeyId, "Smlouva")

    uploadRaw("edited.docx", docx("Data Processing Agreement", "The parties fully agree."), documentId)
      .andIsOk
      .andAssertThatJson {
        node("id").isEqualTo(documentId)
        node("name").isEqualTo("contract.pdf")
        node("format").isEqualTo("PDF")
        node("version").isEqualTo(2)
        node("stateCounts.cs.TRANSLATED").isEqualTo(1)
      }

    segmentKeyIds(documentId).first().assert.isEqualTo(firstKeyId)
    val converted = performProjectAuthGet("documents/$documentId/converted-docx").andIsOk.andReturn()
    XWPFDocument(converted.response.contentAsByteArray.inputStream()).use { doc ->
      doc.paragraphs
        .map { it.text }
        .assert
        .contains("The parties fully agree.")
    }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `detects the format from the content`() {
    save()
    uploadRaw("misnamed.pdf", docx("Hello world.")).andIsOk.andAssertThatJson {
      node("format").isEqualTo("DOCX")
      node("name").isEqualTo("misnamed.pdf")
    }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `rejects PDFs that cannot be converted`() {
    save()
    uploadRaw("broken.pdf", "%PDF-1.7 not a pdf".toByteArray())
      .andIsBadRequest
      .andHasErrorMessage(Message.INVALID_DOCUMENT)
    uploadRaw("scan.pdf", pdf())
      .andIsBadRequest
      .andHasErrorMessage(Message.PDF_HAS_NO_TEXT_LAYER)
    uploadRaw("secret.pdf", encryptedPdf("Secret text"))
      .andIsBadRequest
      .andHasErrorMessage(Message.DOCUMENT_ENCRYPTED)
  }

  @Test
  fun `creates documents project only with the feature`() {
    save()
    val request =
      CreateProjectRequest(
        name = "Contracts",
        languages = listOf(LanguageRequest(name = "English", originalName = "English", tag = "en")),
        organizationId = testData.userAccountBuilder.defaultOrganizationBuilder.self.id,
        type = ProjectType.DOCUMENTS,
      )
    performAuthPost("/v2/projects", request).andIsOk.andAssertThatJson {
      node("type").isEqualTo("DOCUMENTS")
      node("useQaChecks").isEqualTo(true)
    }

    enabledFeaturesProvider.forceEnabled = emptySet()
    performAuthPost("/v2/projects", request.copy(name = "Contracts 2")).andIsNotFound
  }

  private fun upload(
    name: String,
    vararg paragraphs: String,
  ): Long = idOf(uploadRaw(name, docx(*paragraphs)))

  private fun idOf(upload: ResultActions): Long {
    var id = 0L
    upload.andIsOk.andAssertThatJson {
      node("id").asNumber().satisfies { id = it.toLong() }
    }
    return id
  }

  private fun uploadRaw(
    name: String,
    bytes: ByteArray,
    documentId: Long? = null,
  ): ResultActions =
    performProjectAuthMultipart(
      "documents",
      listOf(MockMultipartFile("file", name, null, bytes)),
      documentId?.let { mapOf("documentId" to arrayOf(it.toString())) } ?: mapOf(),
    )

  private fun segmentKeyIds(documentId: Long): List<Long> =
    executeInNewTransaction(platformTransactionManager) {
      documentSegmentRepository.findAllByDocumentIdOrderByPosition(documentId).map { it.key.id }
    }

  private fun trashedKeyIds(keyIds: List<Long>): List<Long> =
    keyService.findSoftDeletedByIdsAndProjectId(keyIds, testData.project.id).map { it.id }

  private fun translate(
    keyId: Long,
    text: String,
  ) {
    executeInNewTransaction(platformTransactionManager) {
      translationService.setForKey(keyService.get(keyId), mapOf("cs" to text))
    }
  }

  private fun exportZip(query: String): MvcResult =
    performProjectAuthGet("documents/export-zip?$query")
      .andIsOk
      .andDo { it.asyncResult }
      .andReturn()

  private fun unzip(bytes: ByteArray): Map<String, ByteArray> =
    ZipInputStream(bytes.inputStream()).use { zip ->
      generateSequence { zip.nextEntry }.associate { it.name to zip.readBytes() }
    }

  private fun docx(vararg paragraphs: String): ByteArray =
    XWPFDocument().use { doc ->
      paragraphs.forEach { doc.createParagraph().createRun().setText(it) }
      ByteArrayOutputStream().also { doc.write(it) }.toByteArray()
    }

  private fun encryptedPdf(text: String): ByteArray {
    val encrypted =
      Loader.loadPDF(pdf(text)).use { document ->
        document.protect(StandardProtectionPolicy("owner", "user", AccessPermission()))
        ByteArrayOutputStream().also { document.save(it) }.toByteArray()
      }
    return encrypted
  }

  private fun pdf(vararg lines: String): ByteArray =
    PDDocument().use { document ->
      val page = PDPage()
      document.addPage(page)
      PDPageContentStream(document, page).use { stream ->
        stream.beginText()
        stream.setFont(PDType1Font(Standard14Fonts.FontName.HELVETICA), 12f)
        stream.newLineAtOffset(72f, 700f)
        lines.forEach {
          stream.showText(it)
          stream.newLineAtOffset(0f, -20f)
        }
        stream.endText()
      }
      ByteArrayOutputStream().also { document.save(it) }.toByteArray()
    }
}
