package io.tolgee.ee.api.v2.controllers

import io.tolgee.configuration.tolgee.machineTranslation.LlmProperties
import io.tolgee.constants.Message
import io.tolgee.development.testDataBuilder.data.PromptTestData
import io.tolgee.dtos.request.llmProvider.LlmProviderRequest
import io.tolgee.fixtures.andAssertThatJson
import io.tolgee.fixtures.andHasErrorMessage
import io.tolgee.fixtures.andIsBadRequest
import io.tolgee.fixtures.andIsForbidden
import io.tolgee.fixtures.andIsNotFound
import io.tolgee.fixtures.andIsOk
import io.tolgee.fixtures.node
import io.tolgee.model.enums.LlmProviderType
import io.tolgee.repository.LlmProviderRepository
import io.tolgee.testing.AuthorizedControllerTest
import io.tolgee.testing.assert
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired

class LlmProviderControllerTest : AuthorizedControllerTest() {
  private lateinit var testData: PromptTestData

  @Autowired
  private lateinit var llmProviderRepository: LlmProviderRepository

  @BeforeEach
  fun setup() {
    testData = PromptTestData()
    testDataService.saveTestData(testData.root)
    llmProperties.enabled = true
    llmProperties.providers =
      mutableListOf(
        LlmProperties.LlmProvider(
          type = LlmProviderType.OPENAI,
          apiUrl = "http://test.com",
        ),
      )
    this.userAccount = testData.organizationOwner.self
  }

  @AfterEach
  fun cleanup() {
    testDataService.cleanTestData(testData.root)
    internalProperties.disableUrlSsrfProtection = true
    webhookProperties.allowLocalAddresses = false
    llmProperties.defaultProvider = null
  }

  @Test
  fun `returns all available llm providers`() {
    this.userAccount = testData.projectReviewer.self
    performAuthGet(
      "/v2/organizations/${testData.organization.self.id}/llm-providers/all-available",
    ).andIsOk.andAssertThatJson {
      node("_embedded.providers").isArray.hasSize(2)
      node("_embedded.providers[0].name").isEqualTo("organization-provider")
      node("_embedded.providers[1].name").isEqualTo("default")
    }
  }

  @Test
  fun `all-available contains synthetic default entry resolving to configured default`() {
    llmProperties.providers =
      mutableListOf(
        LlmProperties.LlmProvider(
          name = "gpt-6",
          type = LlmProviderType.OPENAI,
          apiUrl = "http://test.com",
        ),
        LlmProperties.LlmProvider(
          name = "claude",
          type = LlmProviderType.ANTHROPIC,
          apiUrl = "http://test.com",
        ),
      )
    llmProperties.defaultProvider = "claude"
    performAuthGet(
      "/v2/organizations/${testData.organization.self.id}/llm-providers/all-available",
    ).andIsOk.andAssertThatJson {
      node("_embedded.providers").isArray.hasSize(4)
      node("_embedded.providers[0].name").isEqualTo("default")
      node("_embedded.providers[0].source").isEqualTo("server")
      node("_embedded.providers[0].resolvesToName").isEqualTo("claude")
      node("_embedded.providers[0].type").isEqualTo("ANTHROPIC")
    }
  }

  @Test
  fun `all-available says who runs a server model and where, also for the default entry`() {
    llmProperties.providers = mutableListOf(hostedProvider("mistral", "Mistral", "EU"))
    performAuthGet(
      "/v2/organizations/${testData.organization.self.id}/llm-providers/all-available",
    ).andIsOk.andAssertThatJson {
      node("_embedded.providers").isArray.hasSize(3)
      node("_embedded.providers[0].name").isEqualTo("default")
      node("_embedded.providers[0].operatedBy").isEqualTo("Mistral")
      node("_embedded.providers[0].hostedIn").isEqualTo("EU")
      node("_embedded.providers[1].name").isEqualTo("organization-provider")
      node("_embedded.providers[1].operatedBy").isEqualTo(null)
      node("_embedded.providers[1].hostedIn").isEqualTo(null)
      node("_embedded.providers[2].name").isEqualTo("mistral")
      node("_embedded.providers[2].operatedBy").isEqualTo("Mistral")
      node("_embedded.providers[2].hostedIn").isEqualTo("EU")
    }
  }

  @Test
  fun `all-available does not say who runs the default when an organization provider replaces it`() {
    llmProperties.providers = mutableListOf(hostedProvider("organization-provider", "Mistral", "EU"))
    performAuthGet(
      "/v2/organizations/${testData.organization.self.id}/llm-providers/all-available",
    ).andIsOk.andAssertThatJson {
      node("_embedded.providers").isArray.hasSize(2)
      node("_embedded.providers[0].resolvesToName").isEqualTo("organization-provider")
      node("_embedded.providers[0].operatedBy").isEqualTo(null)
      node("_embedded.providers[0].hostedIn").isEqualTo(null)
    }
  }

  @Test
  fun `all-available says only what is true for all load-balanced server providers of a name`() {
    llmProperties.providers =
      mutableListOf(hostedProvider("gpt", "Microsoft", "EU"), hostedProvider("gpt", "Microsoft", "USA"))
    performAuthGet(
      "/v2/organizations/${testData.organization.self.id}/llm-providers/all-available",
    ).andIsOk.andAssertThatJson {
      node("_embedded.providers").isArray.hasSize(3)
      listOf(0, 2).forEach {
        node("_embedded.providers[$it].operatedBy").isEqualTo("Microsoft")
        node("_embedded.providers[$it].hostedIn").isEqualTo(null)
      }
    }
  }

  private fun hostedProvider(
    name: String,
    operatedBy: String,
    hostedIn: String,
  ) = LlmProperties.LlmProvider(
    name = name,
    type = LlmProviderType.OPENAI,
    apiUrl = "http://test.com",
    operatedBy = operatedBy,
    hostedIn = hostedIn,
  )

  @Test
  fun `synthetic default entry resolves to first provider when not configured`() {
    llmProperties.providers =
      mutableListOf(
        LlmProperties.LlmProvider(
          name = "gpt-6",
          type = LlmProviderType.OPENAI,
          apiUrl = "http://test.com",
        ),
      )
    performAuthGet(
      "/v2/organizations/${testData.organization.self.id}/llm-providers/all-available",
    ).andIsOk.andAssertThatJson {
      node("_embedded.providers[0].name").isEqualTo("default")
      node("_embedded.providers[0].resolvesToName").isEqualTo("gpt-6")
    }
  }

  @Test
  fun `real provider named default suppresses the synthetic entry`() {
    // the setup's server provider keeps the Spring-default name "default"
    performAuthGet(
      "/v2/organizations/${testData.organization.self.id}/llm-providers/all-available",
    ).andIsOk.andAssertThatJson {
      node("_embedded.providers").isArray.hasSize(2)
      node("_embedded.providers[1].name").isEqualTo("default")
      node("_embedded.providers[1].resolvesToName").isEqualTo(null)
    }
  }

  @Test
  fun `prevents viewing other organization providers`() {
    this.userAccount = testData.projectReviewer.self
    performAuthGet(
      "/v2/organizations/${testData.unrelatedOrganization.self.id}/llm-providers/all-available",
    ).andIsNotFound
  }

  @Test
  fun `returns server llm providers`() {
    performAuthGet(
      "/v2/organizations/${testData.organization.self.id}/llm-providers/server-providers",
    ).andIsOk.andAssertThatJson {
      node("_embedded.providers").isArray.hasSize(1)
      node("_embedded.providers[0].name").isEqualTo("default")
      node("_embedded.providers[0].type").isEqualTo("OPENAI")
    }
  }

  @Test
  fun `returns organization llm providers`() {
    performAuthGet(
      "/v2/organizations/${testData.organization.self.id}/llm-providers",
    ).andIsOk.andAssertThatJson {
      node("_embedded.providers").isArray.hasSize(1)
      node("_embedded.providers[0].name").isEqualTo("organization-provider")
    }
  }

  @Test
  fun `adds llm provider`() {
    performAuthPost(
      "/v2/organizations/${testData.organization.self.id}/llm-providers",
      LlmProviderRequest(name = "custom-provider", type = LlmProviderType.OPENAI, apiUrl = "https://api.example.com"),
    ).andIsOk
  }

  @Test
  fun `adds llm provider with thinking`() {
    performAuthPost(
      "/v2/organizations/${testData.organization.self.id}/llm-providers",
      LlmProviderRequest(
        name = "anthropic-provider",
        type = LlmProviderType.ANTHROPIC,
        apiUrl = "https://api.anthropic.com",
        thinking = "between_tools",
      ),
    ).andIsOk.andAssertThatJson {
      node("thinking").isEqualTo("between_tools")
    }
  }

  @Test
  fun `keeps SSRF protection for provider url when webhook local addresses are allowed`() {
    internalProperties.disableUrlSsrfProtection = false
    webhookProperties.allowLocalAddresses = true
    performAuthPost(
      "/v2/organizations/${testData.organization.self.id}/llm-providers",
      LlmProviderRequest(name = "local-provider", type = LlmProviderType.OPENAI, apiUrl = "http://localhost"),
    ).andIsBadRequest.andHasErrorMessage(Message.URL_NOT_VALID)
  }

  @Test
  fun `denies llm provider creation to org member`() {
    this.userAccount = testData.organizationMember.self
    performAuthPost(
      "/v2/organizations/${testData.organization.self.id}/llm-providers",
      LlmProviderRequest(name = "custom-provider", type = LlmProviderType.OPENAI, apiUrl = "https://api.example.com"),
    ).andIsForbidden.andAssertThatJson {
      node("code").isEqualTo("operation_not_permitted")
    }
  }

  @Test
  fun `deletes llm provider`() {
    performAuthDelete(
      "/v2/organizations/${testData.organization.self.id}/llm-providers/${testData.llmProvider.self.id}",
    ).andIsOk
  }

  @Test
  fun `member is denied llm deletion`() {
    this.userAccount = testData.organizationMember.self
    performAuthDelete(
      "/v2/organizations/${testData.organization.self.id}/llm-providers/${testData.llmProvider.self.id}",
    ).andIsForbidden
  }

  @Test
  fun `updates llm provider`() {
    performAuthPut(
      "/v2/organizations/${testData.organization.self.id}/llm-providers/${testData.llmProvider.self.id}",
      LlmProviderRequest(
        name = "updated-provider",
        type = LlmProviderType.OPENAI_AZURE,
        apiUrl = "https://updated.example.com",
        thinking = "adaptive",
      ),
    ).andIsOk.andAssertThatJson {
      node("thinking").isEqualTo("adaptive")
      node("name").isEqualTo("updated-provider")
      node("type").isEqualTo("OPENAI_AZURE")
      node("apiUrl").isEqualTo("https://updated.example.com")
    }
  }

  @Test
  fun `never returns the stored api key`() {
    performAuthGet(
      "/v2/organizations/${testData.organization.self.id}/llm-providers",
    ).andIsOk
      .andAssertThatJson {
        node("_embedded.providers[0].apiKey").isAbsent()
        node("_embedded.providers[0].apiKeySet").isEqualTo(true)
      }.andReturn()
      .response.contentAsString.assert
      .doesNotContain("stored-secret-key")
  }

  @Test
  fun `create response does not contain the api key`() {
    performAuthPost(
      "/v2/organizations/${testData.organization.self.id}/llm-providers",
      LlmProviderRequest(
        name = "custom-provider",
        type = LlmProviderType.OPENAI,
        apiUrl = "https://api.example.com",
        apiKey = "new-secret-key",
      ),
    ).andIsOk.andAssertThatJson {
      node("apiKey").isAbsent()
      node("apiKeySet").isEqualTo(true)
    }
  }

  @Test
  fun `update with empty api key keeps the stored key`() {
    performProviderUpdate(apiKey = "").andIsOk
    storedApiKey().assert.isEqualTo("stored-secret-key")
    performProviderUpdate(apiKey = null).andIsOk
    storedApiKey().assert.isEqualTo("stored-secret-key")
  }

  @Test
  fun `update keeps the key when the api url differs only in trailing slashes`() {
    val provider = llmProviderRepository.findById(testData.llmProvider.self.id).get()
    provider.apiUrl = "https://api.example.com//"
    llmProviderRepository.save(provider)
    performProviderUpdate(apiUrl = "https://api.example.com/", apiKey = "").andIsOk
    storedApiKey().assert.isEqualTo("stored-secret-key")
  }

  @Test
  fun `update with new api key replaces the stored key`() {
    performProviderUpdate(apiKey = "replaced-key").andIsOk.andAssertThatJson {
      node("apiKey").isAbsent()
    }
    storedApiKey().assert.isEqualTo("replaced-key")
  }

  @Test
  fun `update changing the api url without a key drops the stored key`() {
    performProviderUpdate(apiUrl = "https://other.example.com", apiKey = "").andIsOk.andAssertThatJson {
      node("apiKeySet").isEqualTo(false)
    }
    storedApiKey().assert.isNull()
  }

  @Test
  fun `update changing the type without a key drops the stored key`() {
    performProviderUpdate(apiKey = "", type = LlmProviderType.GOOGLE_AI).andIsOk
    storedApiKey().assert.isNull()
  }

  private fun performProviderUpdate(
    apiKey: String?,
    apiUrl: String = testData.llmProvider.self.apiUrl,
    type: LlmProviderType = testData.llmProvider.self.type,
  ) = performAuthPut(
    "/v2/organizations/${testData.organization.self.id}/llm-providers/${testData.llmProvider.self.id}",
    LlmProviderRequest(
      name = "organization-provider",
      type = type,
      apiUrl = apiUrl,
      apiKey = apiKey,
    ),
  )

  private fun storedApiKey() = llmProviderRepository.findById(testData.llmProvider.self.id).get().apiKey

  @Test
  fun `cannot update provider of another organization`() {
    val foreignProviderId = testData.unrelatedLlmProvider.self.id
    val foreignOrgId = testData.unrelatedOrganization.self.id
    performAuthPut(
      "/v2/organizations/${testData.organization.self.id}/llm-providers/$foreignProviderId",
      LlmProviderRequest(
        name = "updated-by-other-org",
        type = LlmProviderType.OPENAI_AZURE,
        apiUrl = "https://other-org.example.com",
      ),
    ).andIsNotFound

    // the foreign provider must be unchanged and still belong to the unrelated organization
    val provider = llmProviderRepository.findById(foreignProviderId).get()
    provider.name.assert.isEqualTo("unrelated-organization-provider")
    provider.type.assert.isEqualTo(LlmProviderType.OPENAI)
    provider.organization.id.assert
      .isEqualTo(foreignOrgId)
  }

  @Test
  fun `denies member to update provider`() {
    this.userAccount = testData.organizationMember.self
    performAuthPut(
      "/v2/organizations/${testData.organization.self.id}/llm-providers/${testData.llmProvider.self.id}",
      LlmProviderRequest(
        name = "updated-provider",
        type = LlmProviderType.OPENAI_AZURE,
        apiUrl = "https://updated.example.com",
      ),
    ).andIsForbidden
  }
}
