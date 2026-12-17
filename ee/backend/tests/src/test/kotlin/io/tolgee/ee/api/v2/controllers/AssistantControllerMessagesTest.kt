package io.tolgee.ee.api.v2.controllers

import io.tolgee.activity.data.ActivityType
import io.tolgee.component.agentTools.AgentToolResult
import io.tolgee.configuration.tolgee.machineTranslation.LlmProperties
import io.tolgee.development.testDataBuilder.data.AssistantTestData
import io.tolgee.dtos.LlmChatMessage
import io.tolgee.dtos.LlmChatParams
import io.tolgee.dtos.LlmChatResult
import io.tolgee.dtos.LlmToolCall
import io.tolgee.ee.data.assistant.AssistantApproval
import io.tolgee.ee.data.assistant.AssistantMessageRequest
import io.tolgee.ee.service.LlmProviderService
import io.tolgee.ee.service.assistant.AssistantEvent
import io.tolgee.ee.service.assistant.AssistantService
import io.tolgee.ee.service.assistant.AssistantToolRunner
import io.tolgee.fixtures.NdJsonParser
import io.tolgee.fixtures.andIsBadRequest
import io.tolgee.fixtures.andIsNotFound
import io.tolgee.fixtures.andIsOk
import io.tolgee.model.Organization
import io.tolgee.model.Project
import io.tolgee.model.UserAccount
import io.tolgee.model.activity.ActivityRevision
import io.tolgee.model.assistant.AssistantConversation
import io.tolgee.model.assistant.AssistantMessage
import io.tolgee.model.assistant.AssistantToolCall
import io.tolgee.model.assistant.AssistantUsage
import io.tolgee.model.enums.LlmProviderType
import io.tolgee.repository.assistant.AssistantConversationRepository
import io.tolgee.repository.assistant.AssistantUsageRepository
import io.tolgee.service.machineTranslation.mtCreditsConsumption.MtCreditsService
import io.tolgee.testing.AuthorizedControllerTest
import io.tolgee.testing.assert
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.doAnswer
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.reset
import org.mockito.kotlin.whenever
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.data.domain.Pageable
import org.springframework.mock.web.MockHttpServletRequest
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean
import org.springframework.test.util.AopTestUtils
import org.springframework.test.util.ReflectionTestUtils
import java.io.IOException
import java.text.SimpleDateFormat
import java.time.Duration
import java.util.concurrent.Semaphore

@SpringBootTest
class AssistantControllerMessagesTest : AuthorizedControllerTest() {
  @MockitoSpyBean
  @Autowired
  lateinit var llmProviderService: LlmProviderService

  @MockitoSpyBean
  @Autowired
  lateinit var toolRunner: AssistantToolRunner

  @Autowired
  lateinit var conversationRepository: AssistantConversationRepository

  @Autowired
  lateinit var usageRepository: AssistantUsageRepository

  @Autowired
  lateinit var mtCreditsService: MtCreditsService

  @Autowired
  lateinit var assistantService: AssistantService

  lateinit var testData: AssistantTestData

  private val script = ArrayDeque<(LlmChatParams) -> LlmChatResult>()
  private val chatCalls = mutableListOf<LlmChatParams>()
  private var callCounter = 0
  private var onTextDelta: ((String) -> Unit)? = null

  private var llmEnabledBefore: Boolean? = null
  private lateinit var llmProvidersBefore: MutableList<LlmProperties.LlmProvider>

  private val organizationId get() = testData.project.organizationOwner.id

  @BeforeEach
  fun setup() {
    script.clear()
    chatCalls.clear()
    testData = AssistantTestData()
    testDataService.saveTestData(testData.root)
    userAccount = testData.user
    llmEnabledBefore = llmProperties.enabled
    llmProvidersBefore = llmProperties.providers
    llmProperties.enabled = true
    setProvider(price = null)
    doAnswer {
      val params = it.getArgument<LlmChatParams>(2)
      chatCalls += params
      onTextDelta = it.getArgument(4)
      script.removeFirst()(params)
    }.whenever(llmProviderService).callChat(any(), any(), any(), anyOrNull(), anyOrNull())
  }

  @AfterEach
  fun cleanup() {
    testDataService.cleanTestData(testData.root)
    llmProperties.enabled = llmEnabledBefore
    llmProperties.providers = llmProvidersBefore
    llmProperties.assistantUserMonthlyCredits = -1
    machineTranslationProperties.freeCreditsAmount = -1
    clearForcedDate()
  }

  @Test
  fun `a plain answer is streamed and stored as one assistant message`() {
    script += answer("Hello there")

    val events = send("Hi")

    events.types().assert.isEqualTo(listOf("conversation", "text", "done"))
    events[1]["text"].assert.isEqualTo("Hello there")
    conversation().messages.assert.isEqualTo(
      listOf(
        AssistantMessage(AssistantMessage.Role.USER, "Hi"),
        AssistantMessage(AssistantMessage.Role.ASSISTANT, "Hello there"),
      ),
    )
  }

  @Test
  fun `streams the answer as text deltas before the full text`() {
    script += {
      onTextDelta!!("Hello")
      onTextDelta!!(" there")
      LlmChatResult("Hello there", emptyList(), null)
    }

    val events = send("Hi")

    events.types().assert.isEqualTo(listOf("conversation", "text_delta", "text_delta", "text", "done"))
    events
      .drop(1)
      .take(3)
      .map { it["text"] }
      .assert
      .isEqualTo(listOf("Hello", " there", "Hello there"))
    conversation()
      .messages
      .last()
      .assert
      .isEqualTo(AssistantMessage(AssistantMessage.Role.ASSISTANT, "Hello there"))
  }

  @Test
  fun `a client gone during streaming still pays for the call and runs no tool`() {
    initMachineTranslationProperties(1000)
    setProvider(price = 2.0)
    setSecurityContext(testData.user)
    script += {
      onTextDelta!!("Hel")
      onTextDelta!!("lo")
      LlmChatResult(
        "Hello",
        listOf(
          LlmToolCall(
            "call-gone",
            "create_keys",
            mapOf("projectId" to testData.project.id, "keys" to listOf(mapOf("name" to "gone-key"))),
          ),
        ),
        null,
        price = 30,
      )
    }
    val events = mutableListOf<AssistantEvent>()

    assistantService.runTurn(
      organizationId,
      AssistantMessageRequest(message = "Hi"),
      MockHttpServletRequest(),
    ) { event ->
      if (event is AssistantEvent.TextDelta) throw IOException("client gone")
      events += event
    }

    events.map { it.type }.assert.isEqualTo(listOf("conversation"))
    usageRepository
      .findAll()
      .single()
      .creditsInCents.assert
      .isEqualTo(30)
    mtCreditsService
      .getCreditBalances(organizationId)
      .creditBalance.assert
      .isEqualTo(970)
    keyService.find(testData.project.id, "gone-key", null).assert.isNull()
    conversation()
      .messages
      .last()
      .text.assert
      .isEqualTo("Hello")
  }

  @Test
  fun `show_translations returns the matching keys to the model`() {
    script += call("show_translations", mapOf("projectId" to testData.project.id, "search" to "dog"))
    script += answer("Here they are")

    val events = send("Show me translations with dog")

    events.toolCall("tool_finished")["status"].assert.isEqualTo("DONE")
    val result = chatCalls[1].messages.last().text!!
    result.assert
      .contains("dog-key")
      .contains("A good dog")
      .contains("editable list in the chat")
    result.assert.doesNotContain("cat-key")
  }

  @Test
  fun `find_and_replace reports the match count and changes nothing`() {
    script +=
      call(
        "find_and_replace",
        mapOf("projectId" to testData.project.id, "languageTag" to "en", "find" to "DOG", "replace" to "cat"),
      )
    script += answer("Pick the keys")

    val events = send("Replace dog with cat in English")

    events.toolCall("tool_finished")["status"].assert.isEqualTo("DONE")
    chatCalls[1]
      .messages
      .last()
      .text!!
      .assert
      .contains("1 matching translation")
      .contains("Nothing was changed yet.")
    keyService.find(testData.project.id, "dog-key", null).assert.isNotNull()
    executeInNewTransaction {
      keyService
        .find(testData.project.id, "dog-key", null)!!
        .translations
        .single()
        .text
    }.assert.isEqualTo("A good dog")
  }

  @Test
  fun `find_and_replace with an unknown language is a tool error`() {
    script +=
      call(
        "find_and_replace",
        mapOf("projectId" to testData.project.id, "languageTag" to "xx", "find" to "dog", "replace" to "cat"),
      )
    script += answer("Sorry")

    val events = send("Replace dog")

    events.toolCall("tool_finished")["status"].assert.isEqualTo("ERROR")
  }

  @Test
  fun `a project of another organization is refused`() {
    script += call("show_translations", mapOf("projectId" to testData.noAccessProject.id))
    script += answer("Sorry")

    send("Show translations")

    chatCalls[1].messages.last().text.assert.isEqualTo(
      "Project ${testData.noAccessProject.id} is not in this organization.",
    )
  }

  @Test
  fun `a project list with one project of another organization is refused`() {
    script +=
      call("show_projects", mapOf("projectIds" to listOf(testData.project.id, testData.viewOnlyProject.id)))
    script += answer("Sorry")

    send("Show my projects")

    chatCalls[1].messages.last().text.assert.isEqualTo(
      "Project ${testData.viewOnlyProject.id} is not in this organization.",
    )
  }

  @Test
  fun `list_projects lists only the turn's organization`() {
    script += call("list_projects", mapOf("organizationId" to testData.otherOrganization.id))
    script += answer("Here")

    send("List my projects")

    chatCalls[1]
      .messages
      .last()
      .text.assert
      .contains(testData.projectB.name)
      .doesNotContain(testData.viewOnlyProject.name)
      .doesNotContain("public_project")
  }

  @Test
  fun `create_project creates the project in the turn's organization`() {
    script +=
      call(
        "create_project",
        mapOf(
          "organizationId" to testData.otherOrganization.id,
          "name" to "Elsewhere",
          "languages" to listOf(mapOf("tag" to "en", "name" to "English")),
        ),
      )
    script += answer("Created")

    send("Create a project")

    executeInNewTransaction {
      entityManager
        .createQuery("select p.organizationOwner.id from Project p where p.name = 'Elsewhere'", Long::class.java)
        .resultList
    }.assert.isEqualTo(listOf(organizationId))
  }

  @Test
  fun `tool runs with the caller's permissions`() {
    userAccount = testData.otherUser
    script +=
      call(
        "create_keys",
        mapOf(
          "projectId" to testData.projectB.id,
          "keys" to listOf(mapOf("name" to "forbidden")),
        ),
      )
    script += answer("Done")

    val events = send("Create a key")

    events.toolCall("tool_finished")["status"].assert.isEqualTo("ERROR")
    keyService.find(testData.projectB.id, "forbidden", null).assert.isNull()
    val toolMessage = chatCalls[1].messages.last()
    toolMessage.role.assert.isEqualTo(LlmChatMessage.Role.TOOL)
    toolMessage.isError.assert.isTrue()
    toolMessage.text.assert.doesNotContain("not in this organization")
  }

  @Test
  fun `two tool calls in different projects each record their activity`() {
    script +=
      calls(
        "create_keys" to mapOf("projectId" to testData.project.id, "keys" to listOf(mapOf("name" to "key-a"))),
        "create_keys" to mapOf("projectId" to testData.projectB.id, "keys" to listOf(mapOf("name" to "key-b"))),
      )
    script += answer("Done")

    val events = send("Create keys")

    events.filter { it["type"] == "tool_finished" }.map { it.toolCallOf()["status"] }.assert.isEqualTo(
      listOf("DONE", "DONE"),
    )
    keyService.find(testData.project.id, "key-a", null).assert.isNotNull()
    keyService.find(testData.projectB.id, "key-b", null).assert.isNotNull()
    revisions(testData.project.id).assert.isEqualTo(listOf(ActivityType.IMPORT to testData.user.id))
    revisions(testData.projectB.id).assert.isEqualTo(listOf(ActivityType.IMPORT to testData.user.id))
  }

  @Test
  fun `destructive tool waits for approval and runs when approved`() {
    scriptListThenDelete()
    script += answer("Deleted")

    val first = send("Delete the key")

    first
      .types()
      .takeLast(2)
      .assert
      .isEqualTo(listOf("approval_required", "done"))
    keyExists().assert.isTrue()

    val second = sendApproval(first.conversationId(), "delete", true)

    second.toolCall("tool_finished")["status"].assert.isEqualTo("DONE")
    second
      .types()
      .takeLast(2)
      .assert
      .isEqualTo(listOf("text", "done"))
    keyExists().assert.isFalse()
  }

  @Test
  fun `destructive tool is not run when declined`() {
    scriptListThenDelete()
    script += answer("Kept")

    val first = send("Delete the key")
    sendApproval(first.conversationId(), "delete", false)

    keyExists().assert.isTrue()
    val toolMessage = chatCalls.last().messages.last()
    toolMessage.toolCallId.assert.isEqualTo("delete")
    toolMessage.text.assert.isEqualTo("The user declined this action.")
    toolMessage.isError.assert.isTrue()
  }

  @Test
  fun `machine_translate waits for approval`() {
    script +=
      call(
        "machine_translate",
        mapOf(
          "projectId" to testData.project.id,
          "keyNames" to listOf("existing-key"),
          "targetLanguageTags" to listOf("cs"),
        ),
      )

    val events = send("Translate")

    events
      .types()
      .takeLast(2)
      .assert
      .isEqualTo(listOf("approval_required", "done"))
    events.toolCall("approval_required")["status"].assert.isEqualTo("PENDING_APPROVAL")
  }

  @Test
  fun `set_ai_context waits for approval`() {
    script += call("set_ai_context", mapOf("projectId" to testData.project.id, "description" to "We sell paper"))

    val events = send("Describe the project")

    events.toolCall("approval_required")["status"].assert.isEqualTo("PENDING_APPROVAL")
    projectService
      .get(testData.project.id)
      .aiTranslatorPromptDescription.assert
      .isNull()
  }

  @Test
  fun `untag_keys waits for approval`() {
    script +=
      call(
        "untag_keys",
        mapOf(
          "projectId" to testData.project.id,
          "keys" to listOf(mapOf("name" to "dog-key")),
          "tags" to listOf("any"),
        ),
      )

    send("Untag").toolCall("approval_required")["status"].assert.isEqualTo("PENDING_APPROVAL")
  }

  @Test
  fun `set_translation_state waits for approval`() {
    script +=
      call(
        "set_translation_state",
        mapOf(
          "projectId" to testData.project.id,
          "keys" to listOf(mapOf("name" to "dog-key")),
          "languages" to listOf("en"),
          "state" to "REVIEWED",
        ),
      )

    send("Review").toolCall("approval_required")["status"].assert.isEqualTo("PENDING_APPROVAL")
  }

  @Test
  fun `show_translations with an unknown tag is a tool error naming it`() {
    script +=
      call(
        "show_translations",
        mapOf("projectId" to testData.project.id, "filterTag" to listOf("nope")),
      )
    script += answer("No such tag")

    send("Show nope").toolCall("tool_finished")["status"].assert.isEqualTo("ERROR")
    chatCalls[1]
      .messages
      .last()
      .text.assert
      .contains("nope")
  }

  @Test
  fun `set_translation runs without approval`() {
    script +=
      call(
        "set_translation",
        mapOf(
          "projectId" to testData.project.id,
          "keyName" to "existing-key",
          "translations" to mapOf("en" to "Updated"),
        ),
      )
    script += answer("Done")

    val events = send("Set it")

    events.toolCall("tool_finished")["status"].assert.isEqualTo("DONE")
    val text =
      executeInNewTransaction {
        translationService
          .getTranslations(listOf(existingKeyId()), listOf(testData.englishLanguage.id))
          .single()
          .text
      }
    text.assert.isEqualTo("Updated")
  }

  @Test
  fun `tool failure is reported to the model`() {
    script +=
      calls(
        "no_such_tool" to emptyMap(),
        "create_keys" to mapOf("projectId" to testData.project.id),
      )
    script += answer("Sorry")

    val events = send("Do things")

    events.filter { it["type"] == "tool_finished" }.map { it.toolCallOf()["status"] }.assert.isEqualTo(
      listOf("ERROR", "ERROR"),
    )
    events
      .types()
      .takeLast(2)
      .assert
      .isEqualTo(listOf("text", "done"))
    chatCalls[1]
      .messages
      .takeLast(2)
      .map { it.isError }
      .assert
      .isEqualTo(listOf(true, true))
  }

  @Test
  fun `conversation is saved after each step`() {
    script += call("list_keys", mapOf("projectId" to testData.project.id))
    script += { throw RuntimeException("provider down") }

    val events = send("List keys")

    events.last().assert.isEqualTo(mapOf("type" to "error", "code" to "llm_error"))
    conversation()
      .messages[1]
      .toolCalls
      .single()
      .status.assert
      .isEqualTo(AssistantToolCall.Status.DONE)
  }

  @Test
  fun `a turn stops with tool_limit after 15 tool calls`() {
    val limit = 15
    script += calls(*Array(limit + 1) { "list_keys" to mapOf<String, Any?>("projectId" to testData.project.id) })

    val events = send("List a lot")

    events.count { it["type"] == "tool_finished" }.assert.isEqualTo(limit)
    events.last().assert.isEqualTo(mapOf("type" to "error", "code" to "tool_limit"))
  }

  @Test
  fun `a user over the monthly cap gets cap_reached and no LLM call`() {
    setForcedDate(SimpleDateFormat("yyyy-MM-dd").parse("2026-03-15"))
    llmProperties.assistantUserMonthlyCredits = 1
    executeInNewTransaction {
      usageRepository.save(
        AssistantUsage().apply {
          userAccount = entityManager.getReference(UserAccount::class.java, testData.user.id)
          organization = entityManager.getReference(Organization::class.java, organizationId)
          period = "2026-03"
          creditsInCents = 100
        },
      )
    }

    val events = send("Hi")

    events.last().assert.isEqualTo(mapOf("type" to "error", "code" to "cap_reached"))
    chatCalls.assert.isEmpty()
  }

  @Test
  fun `an organization without credits gets out_of_credits and no LLM call`() {
    initMachineTranslationProperties(0)
    setProvider(price = 2.0)

    val events = send("Hi")

    events.last().assert.isEqualTo(mapOf("type" to "error", "code" to "out_of_credits"))
    chatCalls.assert.isEmpty()
  }

  @Test
  fun `usage is recorded`() {
    setForcedDate(SimpleDateFormat("yyyy-MM-dd").parse("2026-03-15"))
    initMachineTranslationProperties(1000)
    setProvider(price = 2.0)
    script += { LlmChatResult("Hi", emptyList(), null, price = 30) }

    send("Hi")

    usageRepository
      .findByUserAccountIdAndOrganizationIdAndPeriod(testData.user.id, organizationId, "2026-03")!!
      .creditsInCents
      .assert
      .isEqualTo(30)
    mtCreditsService
      .getCreditBalances(organizationId)
      .creditBalance.assert
      .isEqualTo(970)
  }

  @Test
  fun `concurrent turn is rejected`() {
    script += {
      executeInNewTransaction {
        conversation().title = "changed elsewhere"
      }
      LlmChatResult("Hi", emptyList(), null)
    }

    val events = send("Hi")

    events.types().assert.isEqualTo(listOf("conversation", "error"))
    events.last()["code"].assert.isEqualTo("conversation_busy")
  }

  @Test
  fun `another user's conversation is not found`() {
    val id = saveConversation(testData.otherUser)

    performAuthPost(url(), mapOf("conversationId" to id, "message" to "Hi")).andIsNotFound
  }

  @Test
  fun `approval in another user's conversation is not found`() {
    val id = saveConversation(testData.otherUser, pendingDeleteMessages())

    performAuthPost(url(), approvalBody(id, "delete", true)).andIsNotFound
  }

  @Test
  fun `approval of a call that is not pending is rejected`() {
    scriptListThenDelete()
    val conversationId = send("Delete the key").conversationId()

    performAuthPost(url(), approvalBody(conversationId, "list", true)).andIsBadRequest
    keyExists().assert.isTrue()
  }

  @Test
  fun `replayed approval is rejected`() {
    scriptListThenDelete()
    script += answer("Deleted")
    val conversationId = send("Delete the key").conversationId()
    sendApproval(conversationId, "delete", true)

    performAuthPost(url(), approvalBody(conversationId, "delete", true)).andIsBadRequest
  }

  @Test
  fun `approval from a stale version does not run the tool twice`() {
    scriptListThenDelete()
    script += answer("Deleted")
    val conversationId = send("Delete the key").conversationId()
    val approval =
      AssistantMessageRequest(conversationId = conversationId, approval = AssistantApproval("delete", true))
    val first = mutableListOf<AssistantEvent>()
    val second = mutableListOf<AssistantEvent>()

    setSecurityContext(testData.user)
    // the nested turn needs a second permit even where the test pool allows only one concurrent turn
    turnPermits().release()
    try {
      assistantService.runTurn(organizationId, approval, MockHttpServletRequest()) { event ->
        first += event
        // the first turn has loaded the conversation; the second one runs to the end before the first goes on
        if (event is AssistantEvent.Conversation) {
          assistantService.runTurn(organizationId, approval, MockHttpServletRequest()) { second += it }
        }
      }
    } finally {
      turnPermits().acquire()
    }

    second.filterIsInstance<AssistantEvent.ToolFinished>().single().toolCall.status.assert.isEqualTo(
      AssistantToolCall.Status.DONE,
    )
    first.map { it.type }.assert.isEqualTo(listOf("conversation", "error"))
    (first.last() as AssistantEvent.Error).code.assert.isEqualTo("conversation_busy")
    keyExists().assert.isFalse()
  }

  @Test
  fun `new message closes open calls without declining a running one`() {
    val call = AssistantToolCall("c", "list_keys", "List keys", emptyMap(), AssistantToolCall.Status.QUEUED)
    val id =
      saveConversation(
        testData.user,
        mutableListOf(
          AssistantMessage(AssistantMessage.Role.USER, "Go"),
          AssistantMessage(
            AssistantMessage.Role.ASSISTANT,
            toolCalls =
              listOf(
                call.copy(id = "running", status = AssistantToolCall.Status.RUNNING),
                call.copy(id = "pending", status = AssistantToolCall.Status.PENDING_APPROVAL),
                call.copy(id = "queued"),
              ),
          ),
        ),
      )
    script += answer("Ok")

    post(mapOf("conversationId" to id, "message" to "Something else"))

    conversation().messages[1].toolCalls.map { it.id to (it.status to it.result) }.assert.isEqualTo(
      listOf(
        "running" to (AssistantToolCall.Status.ERROR to "Interrupted before it finished."),
        "pending" to (AssistantToolCall.Status.DECLINED to "The user sent a new message instead of approving."),
        "queued" to (AssistantToolCall.Status.DECLINED to "Not run."),
      ),
    )
  }

  @Test
  fun `a turn past its time budget stops with time_limit before running the tool`() {
    setForcedDate(SimpleDateFormat("yyyy-MM-dd").parse("2026-03-15"))
    script += {
      currentDateProvider.move(Duration.ofSeconds(111))
      LlmChatResult(null, listOf(LlmToolCall("slow", "list_keys", mapOf("projectId" to testData.project.id))), null)
    }

    val events = send("List")

    events.types().assert.isEqualTo(listOf("conversation", "text", "error"))
    events[1]["text"].assert.isEqualTo("")
    events.last()["code"].assert.isEqualTo("time_limit")
  }

  @Test
  fun `time limit is checked before the next LLM call`() {
    setForcedDate(SimpleDateFormat("yyyy-MM-dd").parse("2026-03-15"))
    doAnswer {
      val result = it.callRealMethod()
      currentDateProvider.move(Duration.ofSeconds(111))
      result
    }.whenever(toolRunner).run(any(), any(), any(), any())
    script += call("list_keys", mapOf("projectId" to testData.project.id))

    val events = send("List")
    reset(toolRunner)

    events.types().assert.isEqualTo(listOf("conversation", "text", "tool_started", "tool_finished", "error"))
    events.last()["code"].assert.isEqualTo("time_limit")
    chatCalls.assert.hasSize(1)
  }

  @Test
  fun `turn is rejected when the server is busy`() {
    val permits = turnPermits()
    val drained = permits.drainPermits()
    val events =
      try {
        send("Hi")
      } finally {
        permits.release(drained)
      }

    events.assert.isEqualTo(listOf(mapOf("type" to "error", "code" to "server_busy")))
    chatCalls.assert.isEmpty()
  }

  @Test
  fun `long tool result is truncated`() {
    doReturn(
      AgentToolResult("x".repeat(19_999) + "\uD83D\uDE00y", isError = false),
    ).whenever(toolRunner).run(any(), any(), any(), any())
    script += call("list_keys", mapOf("projectId" to testData.project.id))
    script += answer("Done")

    send("List")
    reset(toolRunner)

    conversation()
      .messages[1]
      .toolCalls
      .single()
      .result.assert
      .isEqualTo("x".repeat(19_999) + "\n[truncated]")
  }

  @Test
  fun `a new message stores the earlier turns' tool results shortened`() {
    doReturn(AgentToolResult("x".repeat(5_000), isError = false))
      .whenever(toolRunner)
      .run(any(), any(), any(), any())
    script += call("list_keys", mapOf("projectId" to testData.project.id))
    script += answer("Done")
    val conversationId = send("List").conversationId()
    reset(toolRunner)
    script += answer("Hi")

    post(mapOf("conversationId" to conversationId, "message" to "Thanks"))

    conversation()
      .messages[1]
      .toolCalls
      .single()
      .result.assert
      .isEqualTo("x".repeat(1_000) + "\n[shortened]")
  }

  @Test
  fun `a new message keeps the earlier create_project result whole for the project card`() {
    val longResult = """{"id":1,"name":"${"x".repeat(5_000)}"}"""
    doReturn(AgentToolResult(longResult, isError = false))
      .whenever(toolRunner)
      .run(any(), any(), any(), any())
    script += call("create_project", mapOf("name" to "App"))
    script += answer("Done")
    val conversationId = send("Create").conversationId()
    reset(toolRunner)
    script += answer("Hi")

    post(mapOf("conversationId" to conversationId, "message" to "Thanks"))

    conversation()
      .messages[1]
      .toolCalls
      .single()
      .result.assert
      .isEqualTo(longResult)
  }

  @Test
  fun `long first message is cut into the title`() {
    script += answer("Hello")

    send("y".repeat(80))

    conversation().title.assert.isEqualTo("y".repeat(59) + "…")
  }

  @Test
  fun `blank message is rejected`() {
    performAuthPost(url(), mapOf("message" to " \n")).andIsBadRequest
    chatCalls.assert.isEmpty()
  }

  @Test
  fun `provider the organization cannot use is rejected`() {
    performAuthPost(url(), mapOf("message" to "Hi", "provider" to "not-a-provider")).andIsBadRequest
    chatCalls.assert.isEmpty()
  }

  @Test
  fun `empty assistant message is not sent to the model`() {
    val id =
      saveConversation(
        testData.user,
        mutableListOf(
          AssistantMessage(AssistantMessage.Role.USER, "Hi"),
          AssistantMessage(AssistantMessage.Role.ASSISTANT, " "),
        ),
      )
    script += answer("Hello")

    post(mapOf("conversationId" to id, "message" to "Again"))

    chatCalls.single().messages.map { it.role to it.text }.assert.isEqualTo(
      listOf(LlmChatMessage.Role.USER to "Hi", LlmChatMessage.Role.USER to "Again"),
    )
  }

  @Test
  fun `message without a project clears the conversation's project`() {
    val id = saveConversation(testData.user, projectId = testData.project.id)
    script += answer("Hello")

    post(mapOf("conversationId" to id, "message" to "Hi"))

    conversation().project.assert.isNull()
  }

  @Test
  fun `non-member of an organization with a public project is rejected`() {
    userAccount = testData.outsider

    val status = performAuthPost(otherOrganizationUrl(), mapOf("message" to "Hi")).andReturn().response.status

    status.assert.isIn(403, 404)
    chatCalls.assert.isEmpty()
  }

  @Test
  fun `user with only a direct project permission in the organization is rejected`() {
    val status = performAuthPost(otherOrganizationUrl(), mapOf("message" to "Hi")).andReturn().response.status

    status.assert.isIn(403, 404)
    chatCalls.assert.isEmpty()
  }

  @Test
  fun `message and approval together are rejected`() {
    performAuthPost(
      url(),
      mapOf("message" to "Hi", "approval" to mapOf("toolCallId" to "x", "approved" to true)),
    ).andIsBadRequest
  }

  private fun saveConversation(
    owner: UserAccount,
    messages: MutableList<AssistantMessage> = mutableListOf(),
    projectId: Long? = null,
  ): Long =
    executeInNewTransaction {
      conversationRepository
        .save(
          AssistantConversation().apply {
            userAccount = entityManager.getReference(UserAccount::class.java, owner.id)
            organization = entityManager.getReference(Organization::class.java, organizationId)
            project = projectId?.let { entityManager.getReference(Project::class.java, it) }
            title = "saved"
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

  private fun approvalBody(
    conversationId: Long,
    toolCallId: String,
    approved: Boolean,
  ) = mapOf(
    "conversationId" to conversationId,
    "approval" to mapOf("toolCallId" to toolCallId, "approved" to approved),
  )

  private fun otherOrganizationUrl() = "/v2/organizations/${testData.otherOrganization.id}/assistant/messages"

  private fun scriptListThenDelete() {
    script += call("list_keys", mapOf("projectId" to testData.project.id), id = "list")
    script +=
      call(
        "delete_keys",
        mapOf("projectId" to testData.project.id, "keyNames" to listOf("existing-key")),
        id = "delete",
      )
  }

  private fun setProvider(price: Double?) {
    llmProperties.providers =
      mutableListOf(
        LlmProperties.LlmProvider(
          type = LlmProviderType.OPENAI,
          tokenPriceInCreditsInput = price,
          tokenPriceInCreditsOutput = price,
          apiUrl = "http://test.com",
        ),
      )
  }

  private fun answer(text: String): (LlmChatParams) -> LlmChatResult = { LlmChatResult(text, emptyList(), null) }

  private fun call(
    name: String,
    arguments: Map<String, Any?>,
    id: String = "call-${++callCounter}",
  ): (LlmChatParams) -> LlmChatResult = { LlmChatResult(null, listOf(LlmToolCall(id, name, arguments)), null) }

  private fun calls(vararg calls: Pair<String, Map<String, Any?>>): (LlmChatParams) -> LlmChatResult {
    val toolCalls = calls.map { (name, arguments) -> LlmToolCall("call-${++callCounter}", name, arguments) }
    return { LlmChatResult(null, toolCalls, null) }
  }

  private fun turnPermits() =
    ReflectionTestUtils.getField(AopTestUtils.getUltimateTargetObject<Any>(assistantService), "turnPermits")
      as Semaphore

  private fun url() = "/v2/organizations/$organizationId/assistant/messages"

  private fun send(message: String): List<Map<String, Any?>> = post(mapOf("message" to message))

  private fun sendApproval(
    conversationId: Long,
    toolCallId: String,
    approved: Boolean,
  ) = post(approvalBody(conversationId, toolCallId, approved))

  @Suppress("UNCHECKED_CAST")
  private fun post(body: Map<String, Any?>): List<Map<String, Any?>> {
    val response =
      performAuthPost(url(), body)
        .andDo { it.getAsyncResult(30000) }
        .andIsOk
        .andReturn()
        .response
    response.contentType.assert.startsWith("application/x-ndjson")
    return NdJsonParser(objectMapper).parse(response.contentAsString) as List<Map<String, Any?>>
  }

  private fun List<Map<String, Any?>>.types() = map { it["type"] }

  private fun List<Map<String, Any?>>.conversationId() =
    (first { it["type"] == "conversation" }["id"] as Number).toLong()

  private fun List<Map<String, Any?>>.toolCall(type: String) = first { it["type"] == type }.toolCallOf()

  @Suppress("UNCHECKED_CAST")
  private fun Map<String, Any?>.toolCallOf() = this["toolCall"] as Map<String, Any?>

  private fun conversation(): AssistantConversation =
    conversationRepository
      .findById(conversationRepository.findListItems(testData.user.id, organizationId, Pageable.unpaged()).single().id)
      .get()

  private fun existingKeyId() = keyService.find(testData.project.id, "existing-key", null)!!.id

  private fun keyExists() = keyService.find(testData.project.id, "existing-key", null) != null

  private fun revisions(projectId: Long) =
    entityManager
      .createQuery("from ActivityRevision ar where ar.projectId = :projectId", ActivityRevision::class.java)
      .setParameter("projectId", projectId)
      .resultList
      .map { it.type to it.authorId }
}
