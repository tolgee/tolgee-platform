package io.tolgee.ee.document

import io.tolgee.ProjectAuthControllerTest
import io.tolgee.batch.BatchJobCancellationManager
import io.tolgee.batch.BatchJobService
import io.tolgee.configuration.tolgee.machineTranslation.LlmProperties
import io.tolgee.constants.Feature
import io.tolgee.constants.MtServiceType
import io.tolgee.development.testDataBuilder.data.DocumentAiTranslationTestData
import io.tolgee.dtos.LlmParams
import io.tolgee.dtos.PromptResult
import io.tolgee.ee.component.PublicEnabledFeaturesProvider
import io.tolgee.ee.component.llm.OpenaiApiService
import io.tolgee.ee.service.prompt.DefaultPromptHelper
import io.tolgee.ee.service.prompt.PromptServiceEeImpl
import io.tolgee.fixtures.andAssertThatJson
import io.tolgee.fixtures.andIsBadRequest
import io.tolgee.fixtures.andIsNotFound
import io.tolgee.fixtures.andIsOk
import io.tolgee.fixtures.waitForNotThrowing
import io.tolgee.model.batch.BatchJobStatus
import io.tolgee.model.enums.LlmProviderType
import io.tolgee.model.enums.TranslationState
import io.tolgee.model.translation.Translation
import io.tolgee.repository.document.DocumentRepository
import io.tolgee.repository.document.DocumentSegmentRepository
import io.tolgee.testing.annotations.ProjectJWTAuthTestMethod
import io.tolgee.testing.assert
import io.tolgee.util.executeInNewTransaction
import org.apache.poi.xwpf.usermodel.XWPFDocument
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.clearInvocations
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.mock.web.MockMultipartFile
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.web.servlet.ResultActions
import java.io.ByteArrayOutputStream
import kotlin.concurrent.thread

class DocumentAiTranslationTest : ProjectAuthControllerTest("/v2/projects/") {
  @Autowired
  private lateinit var enabledFeaturesProvider: PublicEnabledFeaturesProvider

  @Autowired
  private lateinit var batchJobService: BatchJobService

  @Autowired
  private lateinit var promptService: PromptServiceEeImpl

  @Autowired
  private lateinit var batchJobCancellationManager: BatchJobCancellationManager

  @Autowired
  private lateinit var defaultPromptHelper: DefaultPromptHelper

  @Autowired
  private lateinit var documentRepository: DocumentRepository

  @Autowired
  private lateinit var documentSegmentRepository: DocumentSegmentRepository

  @Autowired
  @MockitoBean
  private lateinit var openaiApiService: OpenaiApiService

  lateinit var testData: DocumentAiTranslationTestData

  /** Returns the translation of an item, or null to answer with the source text unchanged. */
  private var answer: (id: String, text: String, call: Int) -> String? = { _, text, _ -> "CS $text" }

  private var jsonToRawLlmResponse: (json: String, call: Int) -> String = { json, _ -> json }

  private val prompts = mutableListOf<String>()

  private val contextPrompts = mutableListOf<String>()

  private val defaultContextResponse = {
    """{"summary": "A mutual NDA.", "terms": [{"term": "Confidential Information", "doNotTranslate": false,
      "translations": [{"language": "cs", "text": "Důvěrné informace"}]}]}"""
  }

  private var contextResponse: () -> String = defaultContextResponse

  @Volatile
  private var startedJobId: Long? = null

  @BeforeEach
  fun setup() {
    enabledFeaturesProvider.forceEnabled = setOf(Feature.DOCUMENT_TRANSLATION)
    llmProperties.enabled = true
    llmProperties.providers =
      mutableListOf(
        LlmProperties.LlmProvider(
          name = "server-provider",
          type = LlmProviderType.OPENAI,
          apiUrl = "http://test.com",
          model = "gpt-test",
        ),
      )
    clearInvocations(openaiApiService)
    prompts.clear()
    contextPrompts.clear()
    contextResponse = defaultContextResponse
    startedJobId = null
    answer = { _, text, _ -> "CS $text" }
    jsonToRawLlmResponse = { json, _ -> json }
    whenever(openaiApiService.defaultAttempts()).thenReturn(listOf(30))
    whenever(openaiApiService.translate(any(), any(), any())).thenAnswer { invocation ->
      val params = invocation.arguments[0] as LlmParams
      val prompt = params.messages.joinToString("\n") { it.text ?: "" }
      if (params.responseSchema.name == "document_context") {
        synchronized(contextPrompts) { contextPrompts += prompt }
        return@thenAnswer PromptResult(contextResponse(), usage = null)
      }
      prompts += prompt
      val translations =
        items(prompt).map { (id, text) ->
          mapOf("id" to id, "text" to (answer(id, text, prompts.size) ?: text))
        }
      PromptResult(
        jsonToRawLlmResponse(objectMapper.writeValueAsString(mapOf("translations" to translations)), prompts.size),
        usage = null,
      )
    }
    testData = DocumentAiTranslationTestData()
    projectSupplier = { testData.project }
  }

  @AfterEach
  fun cleanup() {
    testDataService.cleanTestData(testData.root)
    enabledFeaturesProvider.forceEnabled = null
    llmProperties.enabled = false
    llmProperties.providers = mutableListOf()
  }

  private fun save() {
    testDataService.saveTestData(testData.root)
    userAccount = testData.user
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `translates the empty paragraphs of the document in one request, keeping tags`() {
    save()
    runJob(overwriteExisting = false).assert.isEqualTo(BatchJobStatus.SUCCESS)

    prompts.assert.hasSize(1)
    prompts[0].assert.contains("nda.docx", "The <b1>parties</b1> agree{c1}.", "Last paragraph.")
    prompts[0].assert.doesNotContain("Unreviewed paragraph.\"}", "Reviewed paragraph.\"}")
    cs(1).text.assert.isEqualTo("CS The <b1>parties</b1> agree{c1}.")
    cs(1).state.assert.isEqualTo(TranslationState.TRANSLATED)
    cs(1).auto.assert.isTrue()
    cs(1).mtProvider.assert.isEqualTo(MtServiceType.PROMPT)
    cs(3).text.assert.isEqualTo("Stará verze.")
    cs(4).text.assert.isEqualTo("Zkontrolováno.")
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `the job is in the project history as a batch machine translation`() {
    save()
    runJob(overwriteExisting = false).assert.isEqualTo(BatchJobStatus.SUCCESS)

    performProjectAuthGet("activity").andIsOk.andAssertThatJson {
      node("_embedded.activities").isArray.hasSize(1)
      node("_embedded.activities[0].type").isEqualTo("BATCH_MACHINE_TRANSLATE")
      node("_embedded.activities[0].counts.Translation").isEqualTo(4)
    }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `overwrites unreviewed translations but never reviewed ones`() {
    save()
    runJob(overwriteExisting = true).assert.isEqualTo(BatchJobStatus.SUCCESS)
    cs(3).text.assert.isEqualTo("CS Unreviewed paragraph.")
    cs(4).text.assert.isEqualTo("Zkontrolováno.")
    cs(4).state.assert.isEqualTo(TranslationState.REVIEWED)
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `retries an item with broken tags alone and saves the valid retry`() {
    save()
    answer = { _, text, call ->
      when {
        call == 1 && text.contains("<b1>") -> "CS bez tagů."
        else -> "CS $text"
      }
    }
    runJob(overwriteExisting = false).assert.isEqualTo(BatchJobStatus.SUCCESS)

    prompts.assert.hasSize(2)
    items(prompts[1]).map { it.second }.assert.isEqualTo(listOf("The <b1>parties</b1> agree{c1}."))
    cs(1).text.assert.isEqualTo("CS The <b1>parties</b1> agree{c1}.")
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `leaves an item that stays invalid untranslated and fails the job with the reason`() {
    save()
    answer = { _, text, _ ->
      when {
        text.contains("<b1>") -> "CS bez tagů."
        else -> "CS $text"
      }
    }
    runJob(overwriteExisting = false).assert.isEqualTo(BatchJobStatus.FAILED)

    cs(1).text.assert.isNull()
    cs(2).text.assert.isEqualTo("CS Second paragraph.")
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `keeps a retry that only drops formatting tags`() {
    save()
    answer = { _, text, _ ->
      when {
        text.contains("<b1>") -> "CS bez tagů{c1}."
        else -> "CS $text"
      }
    }
    runJob(overwriteExisting = false).assert.isEqualTo(BatchJobStatus.SUCCESS)

    prompts.assert.hasSize(2)
    cs(1).text.assert.isEqualTo("CS bez tagů{c1}.")
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `salvages a truncated response wrapped in prose and retries only the lost items`() {
    save()
    jsonToRawLlmResponse = { json, call ->
      when (call) {
        1 -> "Sure, here it is:\n```json\n${json.dropLast(3)}"
        else -> json
      }
    }
    runJob(overwriteExisting = false).assert.isEqualTo(BatchJobStatus.SUCCESS)

    prompts.assert.hasSize(2)
    items(prompts[1]).map { it.second }.assert.isEqualTo(listOf("Last paragraph."))
    cs(1).text.assert.isEqualTo("CS The <b1>parties</b1> agree{c1}.")
    cs(5).text.assert.isEqualTo("CS Last paragraph.")
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `upload starts AI translation of the empty paragraphs and the job is in the history`() {
    save()
    val jobId = uploadJobId(uploadRaw("guide.docx", "Hello.", "World."))!!
    waitForJob(jobId).assert.isEqualTo(BatchJobStatus.SUCCESS)

    executeInNewTransaction(platformTransactionManager) {
      translationService
        .getForKeys(segmentKeyIds("guide.docx"), listOf("cs"))
        .map { it.text }
        .assert
        .containsExactlyInAnyOrder("CS Hello.", "CS World.")
    }
    performProjectAuthGet("activity").andIsOk.andAssertThatJson {
      inPath("_embedded.activities[*].type").isArray.containsExactlyInAnyOrder(
        "DOCUMENT_UPLOAD",
        "BATCH_MACHINE_TRANSLATE",
      )
    }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `extracts the document context once and gives it to every chunk`() {
    save()
    val paragraphs = (1..130).map { "Clause $it on the Confidential Information." }.toTypedArray()
    val jobId = uploadJobId(uploadRaw("long.docx", *paragraphs, params = mapOf("autoTranslateLanguageTags" to "cs")))
    waitForJob(jobId!!).assert.isEqualTo(BatchJobStatus.SUCCESS)

    contextPrompts.assert.hasSize(1)
    contextPrompts[0].assert.contains("Clause 1 on", "Clause 130 on", "Czech (cs)")
    prompts.assert.hasSize(3)
    prompts.forEach {
      it.assert.contains("A mutual NDA.", """{"term":"Confidential Information","translation":"Důvěrné informace"}""")
    }

    runJobOn(documentId("long.docx"), listOf("cs"), overwriteExisting = true).assert.isEqualTo(BatchJobStatus.SUCCESS)
    prompts.assert.hasSize(6)
    contextPrompts.assert.hasSize(1)
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `translates without document context when its extraction fails`() {
    save()
    contextResponse = { throw RuntimeException("LLM down") }
    runJob(overwriteExisting = false).assert.isEqualTo(BatchJobStatus.SUCCESS)

    contextPrompts.assert.hasSize(1)
    prompts.single().assert.doesNotContain("Document context:", "Terminology")
    cs(1).text.assert.isEqualTo("CS The <b1>parties</b1> agree{c1}.")
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `a failed extraction is not retried by the other chunks of the job, but by the next job`() {
    save()
    contextResponse = { throw RuntimeException("LLM down") }
    val paragraphs = (1..130).map { "Clause $it." }.toTypedArray()
    val jobId = uploadJobId(uploadRaw("long.docx", *paragraphs, params = mapOf("autoTranslateLanguageTags" to "cs")))
    waitForJob(jobId!!).assert.isEqualTo(BatchJobStatus.SUCCESS)
    prompts.assert.hasSize(3)
    contextPrompts.assert.hasSize(1)

    contextResponse = defaultContextResponse
    runJobOn(documentId("long.docx"), listOf("cs")).assert.isEqualTo(BatchJobStatus.SUCCESS)
    contextPrompts.assert.hasSize(2)
    prompts.last().assert.contains("A mutual NDA.")
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `a new document version gets a new context`() {
    save()
    val first = uploadJobId(uploadRaw("guide.docx", "Hello.", params = mapOf("autoTranslateLanguageTags" to "cs")))
    waitForJob(first!!).assert.isEqualTo(BatchJobStatus.SUCCESS)
    contextResponse = { """{"summary": "A friendly guide.", "terms": []}""" }
    val second =
      uploadJobId(uploadRaw("guide.docx", "Hello.", "Goodbye.", params = mapOf("autoTranslateLanguageTags" to "cs")))
    waitForJob(second!!).assert.isEqualTo(BatchJobStatus.SUCCESS)

    contextPrompts.assert.hasSize(2)
    contextPrompts[1].assert.contains("Goodbye.")
    prompts.last().assert.contains("A friendly guide.")
    prompts.last().assert.doesNotContain("A mutual NDA.")
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `a new target language gets its terms extracted without changing the ones already there`() {
    save()
    runJob(overwriteExisting = true).assert.isEqualTo(BatchJobStatus.SUCCESS)
    contextPrompts.assert.hasSize(1)

    contextResponse = {
      """{"summary": "Changed summary.", "terms": [{"term": "Confidential Information", "doNotTranslate": false,
        "translations": [{"language": "de", "text": "Vertrauliche Informationen"},
                         {"language": "cs", "text": "Tajné informace"}]}]}"""
    }
    runJobOn(testData.document.id, listOf("de")).assert.isEqualTo(BatchJobStatus.SUCCESS)
    contextPrompts.assert.hasSize(2)
    contextPrompts[1].assert.contains("German (de)")
    contextPrompts[1].assert.doesNotContain("Czech (cs)")
    prompts.last().assert.contains("A mutual NDA.", "Vertrauliche Informationen")

    runJob(overwriteExisting = true).assert.isEqualTo(BatchJobStatus.SUCCESS)
    contextPrompts.assert.hasSize(2)
    prompts.last().assert.contains("A mutual NDA.", "Důvěrné informace")
    prompts.last().assert.doesNotContain("Tajné informace")
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `upload starts no AI translation when switched off for the upload or in the project`() {
    save()
    val switchedOff = uploadRaw("a.docx", "Hello.", params = mapOf("autoTranslate" to "false"))
    uploadJobId(switchedOff).assert.isNull()
    skippedReason(switchedOff).assert.isNull()

    performProjectAuthGet("documents/settings").andIsOk.andAssertThatJson {
      node("autoTranslate").isEqualTo(true)
      node("autoTranslateLanguageIds").isNull()
    }
    performProjectAuthPut("documents/settings", mapOf("autoTranslate" to false)).andIsOk
    uploadJobId(uploadRaw("b.docx", "Hello.")).assert.isNull()

    performProjectAuthPut(
      "documents/settings",
      mapOf("autoTranslate" to true, "autoTranslateLanguageIds" to listOf(czechId, 999_999L)),
    ).andIsOk
    performProjectAuthGet("documents/settings").andIsOk.andAssertThatJson {
      node("autoTranslateLanguageIds").isArray.containsExactly(czechId)
    }

    performProjectAuthPut(
      "documents/settings",
      mapOf("autoTranslate" to true, "autoTranslateLanguageIds" to listOf<Long>()),
    ).andIsOk
    val noLanguages = uploadRaw("c.docx", "Hello.")
    uploadJobId(noLanguages).assert.isNull()
    skippedReason(noLanguages).assert.isEqualTo("NO_LANGUAGES")

    val jobId = uploadJobId(uploadRaw("d.docx", "Hello.", params = mapOf("autoTranslateLanguageTags" to "cs")))
    waitForJob(jobId!!).assert.isEqualTo(BatchJobStatus.SUCCESS)
    uploadRaw("e.docx", "Hello.", params = mapOf("autoTranslateLanguageTags" to "xx")).andIsNotFound
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `upload succeeds without AI translation when the uploader may not batch translate or no LLM is configured`() {
    save()
    userAccount = testData.keysCreator
    val noPermission = uploadRaw("a.docx", "Hello.")
    uploadJobId(noPermission).assert.isNull()
    skippedReason(noPermission).assert.isEqualTo("NO_PERMISSION")

    userAccount = testData.user
    llmProperties.enabled = false
    llmProperties.providers = mutableListOf()
    val noProvider = uploadRaw("b.docx", "Hello.")
    uploadJobId(noProvider).assert.isNull()
    skippedReason(noProvider).assert.isEqualTo("NO_LLM_PROVIDER")
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `translates only the selected paragraphs with their neighbours as context`() {
    save()
    runJob(overwriteExisting = false, keyIds = listOf(testData.keys[2].id)).assert.isEqualTo(BatchJobStatus.SUCCESS)

    items(prompts.single()).map { it.second }.assert.isEqualTo(listOf("Second paragraph."))
    prompts.single().assert.contains("The <b1>parties</b1> agree{c1}.", "Last paragraph.")
    cs(2).text.assert.isEqualTo("CS Second paragraph.")
    cs(5).text.assert.isNull()
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `cancelling during an LLM request cancels the job`() {
    save()
    answer = { _, text, _ ->
      waitForNotThrowing(pollTime = 50, timeout = 10_000) { startedJobId.assert.isNotNull() }
      val cancelling = thread { batchJobCancellationManager.cancel(startedJobId!!) }
      cancelling.join(2_000)
      "CS $text"
    }
    runJob(overwriteExisting = false).assert.isEqualTo(BatchJobStatus.CANCELLED)
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `rejects keys of another document and works only with the feature`() {
    save()
    performProjectAuthPost(
      "documents/${testData.document.id}/ai-translate",
      mapOf("languageTags" to listOf("cs"), "keyIds" to listOf(-1L)),
    ).andIsBadRequest
    enabledFeaturesProvider.forceEnabled = setOf()
    performProjectAuthPost(
      "documents/${testData.document.id}/ai-translate",
      mapOf("languageTags" to listOf("cs")),
    ).andIsNotFound
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `single paragraph prompt gets the neighbouring paragraphs as context`() {
    save()
    val prompt =
      executeInNewTransaction(platformTransactionManager) {
        promptService.getPrompt(
          testData.project.id,
          defaultPromptHelper.getDefaultPrompt().template!!,
          testData.keys[2].id,
          czechId,
          null,
        )
      }
    prompt.assert.contains("The <b1>parties</b1> agree{c1}.", "Stará verze.", "Last paragraph.")
  }

  private fun runJobOn(
    documentId: Long,
    languageTags: List<String>,
    overwriteExisting: Boolean = true,
  ): BatchJobStatus {
    val body = mapOf("languageTags" to languageTags, "overwriteExisting" to overwriteExisting)
    val response = performProjectAuthPost("documents/$documentId/ai-translate", body).andIsOk.andReturn()
    return waitForJob(objectMapper.readTree(response.response.contentAsString).get("id").asLong())
  }

  private fun documentId(name: String) = documentRepository.findAll().single { it.name == name }.id

  private fun skippedReason(result: ResultActions): String? =
    objectMapper
      .readTree(result.andReturn().response.contentAsString)
      .get("autoTranslationSkippedReason")
      ?.takeIf { !it.isNull }
      ?.asString()

  private fun runJob(
    overwriteExisting: Boolean,
    keyIds: List<Long>? = null,
  ): BatchJobStatus {
    val body =
      mapOf("languageTags" to listOf("cs"), "overwriteExisting" to overwriteExisting) +
        (keyIds?.let { mapOf("keyIds" to it) } ?: emptyMap())
    val response =
      performProjectAuthPost("documents/${testData.document.id}/ai-translate", body).andIsOk.andReturn()
    val jobId = objectMapper.readTree(response.response.contentAsString).get("id").asLong()
    startedJobId = jobId
    return waitForJob(jobId)
  }

  private fun waitForJob(jobId: Long): BatchJobStatus {
    var status: BatchJobStatus? = null
    waitForNotThrowing(pollTime = 100, timeout = 30_000) {
      status = batchJobService.getJobDtoNoCache(jobId).status
      status!!.completed.assert.isTrue()
    }
    return status!!
  }

  private val czechId get() =
    testData.projectBuilder
      .getLanguageByTag("cs")!!
      .self.id

  private fun cs(index: Int): Translation =
    executeInNewTransaction(platformTransactionManager) {
      translationService.getOrCreate(
        testData.project.id,
        testData.keys[index].id,
        czechId,
      )
    }

  private fun uploadRaw(
    name: String,
    vararg paragraphs: String,
    params: Map<String, String> = mapOf(),
  ): ResultActions {
    val docx =
      XWPFDocument().use { doc ->
        paragraphs.forEach { doc.createParagraph().createRun().setText(it) }
        ByteArrayOutputStream().also { doc.write(it) }.toByteArray()
      }
    return performProjectAuthMultipart(
      "documents",
      listOf(MockMultipartFile("file", name, null, docx)),
      params.mapValues { arrayOf(it.value) },
    )
  }

  private fun uploadJobId(result: ResultActions): Long? =
    objectMapper
      .readTree(
        result.andIsOk
          .andReturn()
          .response.contentAsString,
      ).get("aiTranslationJob")
      ?.get("id")
      ?.asLong()

  private fun segmentKeyIds(documentName: String): List<Long> =
    executeInNewTransaction(platformTransactionManager) {
      val document = documentRepository.findAll().single { it.name == documentName }
      documentSegmentRepository.findAllByDocumentIdOrderByPosition(document.id).map { it.key.id }
    }

  private fun items(prompt: String): List<Pair<String, String>> =
    prompt
      .substringAfter("Items to translate:")
      .substringBefore("\n\n")
      .lines()
      .filter { it.startsWith("{\"id\"") }
      .map { line ->
        val node = objectMapper.readTree(line)
        node.get("id").asString() to node.get("text").asString()
      }
}
