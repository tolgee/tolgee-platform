package io.tolgee.ee.assistant

import io.tolgee.AbstractSpringTest
import io.tolgee.development.testDataBuilder.data.BaseTestData
import io.tolgee.model.Organization
import io.tolgee.model.Project
import io.tolgee.model.UserAccount
import io.tolgee.model.assistant.AssistantConversation
import io.tolgee.model.assistant.AssistantMessage
import io.tolgee.model.assistant.AssistantToolCall
import io.tolgee.model.assistant.AssistantUsage
import io.tolgee.repository.assistant.AssistantConversationRepository
import io.tolgee.repository.assistant.AssistantUsageRepository
import io.tolgee.service.project.ProjectHardDeletingService
import io.tolgee.testing.assert
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest

@SpringBootTest
class AssistantStorageTest : AbstractSpringTest() {
  @Autowired
  lateinit var conversationRepository: AssistantConversationRepository

  @Autowired
  lateinit var usageRepository: AssistantUsageRepository

  @Autowired
  lateinit var projectHardDeletingService: ProjectHardDeletingService

  lateinit var testData: BaseTestData

  @BeforeEach
  fun setup() {
    testData = BaseTestData()
    testDataService.saveTestData(testData.root)
  }

  @AfterEach
  fun cleanup() {
    testDataService.cleanTestData(testData.root)
  }

  @Test
  fun `messages survive a round trip`() {
    val messages =
      mutableListOf(
        AssistantMessage(AssistantMessage.Role.USER, text = "Create a key"),
        AssistantMessage(
          AssistantMessage.Role.ASSISTANT,
          toolCalls =
            listOf(
              AssistantToolCall(
                id = "call-1",
                name = "create_key",
                title = "Create key",
                arguments = mapOf("name" to "hello", "count" to 1),
                status = AssistantToolCall.Status.DONE,
                result = "ok",
              ),
            ),
        ),
      )
    val id = saveConversation(messages).id

    val loaded =
      executeInNewTransaction {
        conversationRepository
          .findById(id)
          .get()
          .messages
          .toList()
      }

    loaded.assert.isEqualTo(messages)
  }

  @Test
  fun `hard deleting the project keeps the conversation`() {
    val id = saveConversation().id

    executeInNewTransaction {
      projectHardDeletingService.hardDeleteProject(projectService.get(testData.project.id))
    }

    val project = executeInNewTransaction { conversationRepository.findById(id).get().project }
    project.assert.isNull()
  }

  @Test
  fun `deleting the organization succeeds with assistant rows and the foreign keys cascade`() {
    saveConversation()
    val organization = testData.project.organizationOwner
    executeInNewTransaction {
      usageRepository.save(
        AssistantUsage().apply {
          userAccount = entityManager.getReference(UserAccount::class.java, testData.user.id)
          this.organization = entityManager.getReference(Organization::class.java, organization.id)
          period = "2026-12"
          creditsInCents = 5
        },
      )
    }

    executeInNewTransaction { organizationService.delete(organizationService.get(organization.id)) }

    val rules =
      executeInNewTransaction {
        entityManager
          .createNativeQuery(
            """
            select c.conrelid::regclass || '.' || c.confrelid::regclass || ':' || c.confdeltype::text
            from pg_constraint c
            where c.contype = 'f' and c.conrelid::regclass::text in ('assistant_conversation', 'assistant_usage')
            """,
          ).resultList
      }
    rules.assert.containsExactlyInAnyOrder(
      "assistant_conversation.user_account:c",
      "assistant_conversation.organization:c",
      "assistant_conversation.project:n",
      "assistant_usage.user_account:c",
      "assistant_usage.organization:c",
    )
  }

  private fun saveConversation(messages: MutableList<AssistantMessage> = mutableListOf()): AssistantConversation =
    executeInNewTransaction {
      conversationRepository.save(
        AssistantConversation().apply {
          userAccount = entityManager.getReference(UserAccount::class.java, testData.user.id)
          organization = entityManager.getReference(Organization::class.java, testData.project.organizationOwner.id)
          project = entityManager.getReference(Project::class.java, testData.project.id)
          title = "t"
          this.messages = messages
        },
      )
    }
}
