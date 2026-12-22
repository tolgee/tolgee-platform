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
import io.tolgee.testing.annotations.ProjectJWTAuthTestMethod
import io.tolgee.testing.assert
import io.tolgee.util.executeInNewTransaction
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
import org.springframework.test.context.bean.override.mockito.MockitoBean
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
  @MockitoBean
  private lateinit var openaiApiService: OpenaiApiService

  lateinit var testData: DocumentAiTranslationTestData

  /** Returns the translation of an item, or null to answer with the source text unchanged. */
  private var answer: (id: String, text: String, call: Int) -> String? = { _, text, _ -> "CS $text" }

  private val prompts = mutableListOf<String>()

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
    startedJobId = null
    answer = { _, text, _ -> "CS $text" }
    whenever(openaiApiService.defaultAttempts()).thenReturn(listOf(30))
    whenever(openaiApiService.translate(any(), any(), any())).thenAnswer { invocation ->
      val prompt = (invocation.arguments[0] as LlmParams).messages.joinToString("\n") { it.text ?: "" }
      prompts += prompt
      val translations =
        items(prompt).map { (id, text) ->
          mapOf("id" to id, "text" to (answer(id, text, prompts.size) ?: text))
        }
      PromptResult(objectMapper.writeValueAsString(mapOf("translations" to translations)), usage = null)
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
