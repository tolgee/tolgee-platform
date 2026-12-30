package io.tolgee.ee.api.v2.controllers

import io.tolgee.ProjectAuthControllerTest
import io.tolgee.configuration.tolgee.machineTranslation.LlmProperties
import io.tolgee.constants.Message
import io.tolgee.constants.MtServiceType
import io.tolgee.development.testDataBuilder.data.OrganizationLlmProviderCreditsTestData
import io.tolgee.development.testDataBuilder.data.OrganizationLlmProviderCreditsTestData.Companion.OPPER_ORGANIZATION_PROVIDER
import io.tolgee.development.testDataBuilder.data.OrganizationLlmProviderCreditsTestData.Companion.ORGANIZATION_PROVIDER
import io.tolgee.development.testDataBuilder.data.OrganizationLlmProviderCreditsTestData.Companion.TOLGEE_TYPE_ORGANIZATION_PROVIDER
import io.tolgee.dtos.request.SuggestRequestDto
import io.tolgee.dtos.request.prompt.PromptRunDto
import io.tolgee.fixtures.andAssertThatJson
import io.tolgee.fixtures.andHasErrorMessage
import io.tolgee.fixtures.andIsBadRequest
import io.tolgee.fixtures.andIsOk
import io.tolgee.fixtures.mapResponseTo
import io.tolgee.fixtures.waitForNotThrowing
import io.tolgee.model.enums.LlmProviderType
import io.tolgee.testing.assert
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.test.web.servlet.ResultActions

class OrganizationLlmProviderCreditsTest : ProjectAuthControllerTest("/v2/projects/") {
  private lateinit var testData: OrganizationLlmProviderCreditsTestData

  private var llmEnabledBefore: Boolean? = null
  private lateinit var llmProvidersBefore: MutableList<LlmProperties.LlmProvider>
  private var fakeLlmProvidersBefore = false
  private var creditsPerUsdBefore: Double? = null

  @BeforeEach
  fun setup() {
    testData = OrganizationLlmProviderCreditsTestData()
    testDataService.saveTestData(testData.root)
    llmEnabledBefore = llmProperties.enabled
    llmProvidersBefore = llmProperties.providers
    fakeLlmProvidersBefore = internalProperties.fakeLlmProviders
    creditsPerUsdBefore = llmProperties.creditsPerUsd
    llmProperties.enabled = true
    llmProperties.providers =
      mutableListOf(
        LlmProperties.LlmProvider(
          type = LlmProviderType.OPENAI,
          tokenPriceInCreditsInput = 2.0,
          tokenPriceInCreditsOutput = 2.0,
          apiUrl = "http://test.com",
        ),
        LlmProperties.LlmProvider(
          name = SERVER_PROVIDER_WITHOUT_PRICE,
          type = LlmProviderType.OPENAI,
          apiUrl = "http://test.com",
        ),
      )
    internalProperties.fakeLlmProviders = true
    initMachineTranslationProperties(0)
    this.userAccount = testData.user
  }

  @AfterEach
  fun cleanup() {
    testDataService.cleanTestData(testData.root)
    machineTranslationProperties.freeCreditsAmount = -1
    llmProperties.enabled = llmEnabledBefore
    llmProperties.providers = llmProvidersBefore
    internalProperties.fakeLlmProviders = fakeLlmProvidersBefore
    llmProperties.creditsPerUsd = creditsPerUsdBefore
  }

  @Test
  fun `runs prompt on organization provider when out of credits`() {
    runPrompt(ORGANIZATION_PROVIDER).andIsOk.andAssertThatJson {
      node("result").isString.contains("response from: $ORGANIZATION_PROVIDER")
      node("price").isEqualTo(0)
    }
  }

  @Test
  fun `does not run prompt on server provider when out of credits`() {
    runPrompt("default").andIsBadRequest.andHasErrorMessage(Message.OUT_OF_CREDITS)
  }

  @Test
  fun `runs prompt on server provider without price when out of credits`() {
    runPrompt(SERVER_PROVIDER_WITHOUT_PRICE).andIsOk.andAssertThatJson {
      node("price").isEqualTo(0)
    }
  }

  @Test
  fun `does not run prompt on organization provider reporting its own price when out of credits`() {
    runPrompt(TOLGEE_TYPE_ORGANIZATION_PROVIDER).andIsBadRequest.andHasErrorMessage(Message.OUT_OF_CREDITS)
  }

  @Test
  fun `runs prompt on organization Opper provider when out of credits`() {
    llmProperties.creditsPerUsd = 1000.0
    runPrompt(OPPER_ORGANIZATION_PROVIDER).andIsOk.andAssertThatJson {
      node("price").isEqualTo(0)
    }
  }

  @Test
  fun `machine translates with organization provider when out of credits`() {
    suggest(setOf(MtServiceType.PROMPT)).andIsOk.andAssertThatJson {
      node("result.PROMPT.output").isEqualTo("response from: $ORGANIZATION_PROVIDER")
    }
  }

  @Test
  fun `does not machine translate with a paid service next to organization provider when out of credits`() {
    suggest(setOf(MtServiceType.PROMPT, MtServiceType.GOOGLE))
      .andIsBadRequest
      .andHasErrorMessage(Message.OUT_OF_CREDITS)
  }

  @Test
  fun `playground batch preview fails on server provider when out of credits`() {
    val jobId = startPlaygroundBatch("default")

    waitForJobStatus(jobId, "FAILED")
    getJob(jobId).andAssertThatJson { node("errorMessage").isEqualTo(Message.OUT_OF_CREDITS.code) }
    playgroundResults().andAssertThatJson { node("_embedded").isAbsent() }
  }

  @Test
  fun `playground batch preview consumes credits on server provider`() {
    initMachineTranslationProperties(1000)
    val balanceBefore = creditBalance()

    waitForJobStatus(startPlaygroundBatch("default"), "SUCCESS")

    playgroundResults().andAssertThatJson { node("_embedded.results").isArray.hasSize(1) }
    creditBalance().assert.isLessThan(balanceBefore)
  }

  @Test
  fun `playground batch preview runs on organization provider when out of credits`() {
    waitForJobStatus(startPlaygroundBatch(ORGANIZATION_PROVIDER), "SUCCESS")

    playgroundResults().andAssertThatJson {
      node("_embedded.results[0].translation").isEqualTo("response from: $ORGANIZATION_PROVIDER")
    }
  }

  private fun startPlaygroundBatch(provider: String): Long {
    val response =
      performAuthPost(
        "/v2/projects/${testData.project.id}/start-batch-job/ai-playground-translate",
        mapOf(
          "keyIds" to listOf(testData.key.id),
          "targetLanguageIds" to listOf(testData.czech.id),
          "llmPrompt" to mapOf("name" to "Preview", "providerName" to provider),
        ),
      ).andIsOk.andReturn().mapResponseTo<Map<String, Any>>()
    return (response["id"] as Number).toLong()
  }

  private fun getJob(jobId: Long) = performAuthGet("/v2/projects/${testData.project.id}/batch-jobs/$jobId")

  private fun waitForJobStatus(
    jobId: Long,
    status: String,
  ) {
    waitForNotThrowing(pollTime = 100, timeout = 30_000) {
      getJob(jobId).andIsOk.andAssertThatJson { node("status").isEqualTo(status) }
    }
  }

  private fun playgroundResults(): ResultActions =
    performAuthPost(
      "/v2/projects/${testData.project.id}/ai-playground-result",
      mapOf("keys" to listOf(testData.key.id), "languages" to listOf(testData.czech.id)),
    ).andIsOk

  private fun creditBalance(): Long =
    mtCreditBucketService.getCreditBalances(testData.project.organizationOwner.id).creditBalance

  private fun runPrompt(provider: String): ResultActions {
    return performAuthPost(
      "/v2/projects/${testData.project.id}/prompts/run",
      PromptRunDto(
        template = null,
        keyId = testData.key.id,
        targetLanguageId = testData.czech.id,
        provider = provider,
        basicPromptOptions = null,
      ),
    )
  }

  private fun suggest(services: Set<MtServiceType>): ResultActions {
    return performAuthPost(
      "/v2/projects/${testData.project.id}/suggest/machine-translations",
      SuggestRequestDto(
        keyId = testData.key.id,
        targetLanguageId = testData.czech.id,
        services = services,
      ),
    )
  }

  companion object {
    private const val SERVER_PROVIDER_WITHOUT_PRICE = "server-provider-without-price"
  }
}
