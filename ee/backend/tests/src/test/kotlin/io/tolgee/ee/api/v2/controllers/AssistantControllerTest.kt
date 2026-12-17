package io.tolgee.ee.api.v2.controllers

import io.tolgee.configuration.tolgee.machineTranslation.LlmProperties
import io.tolgee.development.testDataBuilder.data.AssistantTestData
import io.tolgee.fixtures.andAssertThatJson
import io.tolgee.fixtures.andIsForbidden
import io.tolgee.fixtures.andIsNotFound
import io.tolgee.fixtures.andIsOk
import io.tolgee.model.Organization
import io.tolgee.model.UserAccount
import io.tolgee.model.assistant.AssistantConversation
import io.tolgee.model.assistant.AssistantMessage
import io.tolgee.model.assistant.AssistantToolCall
import io.tolgee.model.assistant.AssistantUsage
import io.tolgee.model.enums.LlmProviderType
import io.tolgee.repository.assistant.AssistantConversationRepository
import io.tolgee.repository.assistant.AssistantUsageRepository
import io.tolgee.testing.AuthorizedControllerTest
import io.tolgee.testing.assert
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import java.text.SimpleDateFormat

@SpringBootTest
class AssistantControllerTest : AuthorizedControllerTest() {
  @Autowired
  lateinit var conversationRepository: AssistantConversationRepository

  @Autowired
  lateinit var usageRepository: AssistantUsageRepository

  lateinit var testData: AssistantTestData

  private var llmEnabledBefore: Boolean? = null
  private lateinit var llmProvidersBefore: MutableList<LlmProperties.LlmProvider>

  private val organizationId get() = testData.project.organizationOwner.id

  @BeforeEach
  fun setup() {
    testData = AssistantTestData()
    testDataService.saveTestData(testData.root)
    userAccount = testData.user
    llmEnabledBefore = llmProperties.enabled
    llmProvidersBefore = llmProperties.providers
    llmProperties.enabled = true
    setProvider(LlmProviderType.ANTHROPIC)
  }

  @AfterEach
  fun cleanup() {
    testDataService.cleanTestData(testData.root)
    llmProperties.enabled = llmEnabledBefore
    llmProperties.providers = llmProvidersBefore
    llmProperties.assistantUserMonthlyCredits = -1
    clearForcedDate()
  }

  @Test
  fun `info shows the provider, usage and cap`() {
    setForcedDate(SimpleDateFormat("yyyy-MM-dd").parse("2026-03-15"))
    llmProperties.assistantUserMonthlyCredits = 10
    saveUsage("2026-03", 250)
    saveUsage("2026-02", 900)

    performAuthGet(infoUrl()).andIsOk.andAssertThatJson {
      node("enabled").isEqualTo(true)
      node("providers").isEqualTo(listOf(mapOf("name" to "anthropic", "type" to "ANTHROPIC")))
      node("usedCredits").isEqualTo(2)
      node("creditLimit").isEqualTo(10)
    }
  }

  @Test
  fun `info has no limit when there is no cap`() {
    performAuthGet(infoUrl()).andIsOk.andAssertThatJson {
      node("usedCredits").isEqualTo(0)
      node("creditLimit").isNull()
    }
  }

  @Test
  fun `info is disabled when no provider supports chat`() {
    setProvider(LlmProviderType.GOOGLE_AI)

    performAuthGet(infoUrl()).andIsOk.andAssertThatJson {
      node("enabled").isEqualTo(false)
      node("providers").isArray.isEmpty()
    }
  }

  @Test
  fun `info is disabled when llm is disabled`() {
    llmProperties.enabled = false

    performAuthGet(infoUrl()).andIsOk.andAssertThatJson {
      node("enabled").isEqualTo(false)
    }
  }

  @Test
  fun `lists only the caller's conversations of the organization, newest first`() {
    val first = saveConversation(testData.user, title = "first")
    val second = saveConversation(testData.user, title = "second")
    saveConversation(testData.otherUser, title = "not mine")

    performAuthGet(conversationsUrl()).andIsOk.andAssertThatJson {
      node("page.totalElements").isEqualTo(2)
      node("_embedded.assistantConversationSimpleModelList").isArray.hasSize(2)
      node("_embedded.assistantConversationSimpleModelList[0].id").isEqualTo(second)
      node("_embedded.assistantConversationSimpleModelList[0].title").isEqualTo("second")
      node("_embedded.assistantConversationSimpleModelList[1].id").isEqualTo(first)
    }
  }

  @Test
  fun `gets a conversation with its messages`() {
    val messages = pendingDeleteMessages()
    val id = saveConversation(testData.user, messages, "pending")

    performAuthGet("${conversationsUrl()}/$id").andIsOk.andAssertThatJson {
      node("id").isEqualTo(id)
      node("title").isEqualTo("pending")
      node("provider").isEqualTo("anthropic")
      node("messages[0].role").isEqualTo("ASSISTANT")
      node("messages[0].toolCalls[0].status").isEqualTo("PENDING_APPROVAL")
      node("messages[0].toolCalls[0].name").isEqualTo("delete_keys")
    }
  }

  @Test
  fun `another user's conversation is not found`() {
    val id = saveConversation(testData.otherUser)

    performAuthGet("${conversationsUrl()}/$id").andIsNotFound
  }

  @Test
  fun `a conversation is not found through another organization of its owner`() {
    userAccount = testData.otherUser
    val id = saveConversation(testData.otherUser, organization = testData.otherOrganization)

    performAuthGet("/v2/organizations/$organizationId/assistant/conversations/$id").andIsNotFound
  }

  @Test
  fun `non-member of the organization is forbidden`() {
    userAccount = testData.outsider
    val base = "/v2/organizations/${testData.otherOrganization.id}/assistant"

    performAuthGet("$base/info").andIsForbidden
    performAuthGet("$base/conversations").andIsForbidden
    performAuthGet("$base/conversations/1").andIsForbidden
  }

  private fun infoUrl() = "${base()}/info"

  private fun conversationsUrl() = "${base()}/conversations"

  private fun base() = "/v2/organizations/$organizationId/assistant"

  private fun setProvider(type: LlmProviderType) {
    llmProperties.providers =
      mutableListOf(LlmProperties.LlmProvider(name = type.name.lowercase(), type = type, apiUrl = "http://test.com"))
  }

  private fun saveUsage(
    period: String,
    credits: Long,
  ) = executeInNewTransaction {
    usageRepository.save(
      AssistantUsage().apply {
        userAccount = entityManager.getReference(UserAccount::class.java, testData.user.id)
        organization = entityManager.getReference(Organization::class.java, organizationId)
        this.period = period
        this.creditsInCents = credits
      },
    )
  }

  private fun saveConversation(
    owner: UserAccount,
    messages: MutableList<AssistantMessage> = mutableListOf(),
    title: String = "saved",
    organization: Organization? = null,
  ): Long =
    executeInNewTransaction {
      conversationRepository
        .save(
          AssistantConversation().apply {
            userAccount = entityManager.getReference(UserAccount::class.java, owner.id)
            this.organization =
              entityManager.getReference(Organization::class.java, organization?.id ?: organizationId)
            this.title = title
            provider = "anthropic"
            this.messages = messages
          },
        ).id
    }

  private fun pendingDeleteMessages() =
    mutableListOf(
      AssistantMessage(
        AssistantMessage.Role.ASSISTANT,
        toolCalls =
          listOf(
            AssistantToolCall(
              "delete",
              "delete_keys",
              "Delete keys",
              mapOf("projectId" to testData.project.id, "keyNames" to listOf("existing-key")),
              AssistantToolCall.Status.PENDING_APPROVAL,
            ),
          ),
      ),
    )
}
