package io.tolgee.ee.service.assistant

import io.sentry.Sentry
import io.tolgee.component.CurrentDateProvider
import io.tolgee.configuration.tolgee.TolgeeProperties
import io.tolgee.constants.Message
import io.tolgee.constants.MtServiceType
import io.tolgee.dtos.AssistantConversationListItem
import io.tolgee.dtos.LlmChatParams
import io.tolgee.dtos.LlmChatResult
import io.tolgee.dtos.LlmProviderDto
import io.tolgee.dtos.LlmToolDefinition
import io.tolgee.ee.data.assistant.AssistantApproval
import io.tolgee.ee.data.assistant.AssistantMessageRequest
import io.tolgee.ee.service.LlmProviderService
import io.tolgee.events.OnAfterMachineTranslationEvent
import io.tolgee.events.OnBeforeMachineTranslationEvent
import io.tolgee.exceptions.BadRequestException
import io.tolgee.exceptions.NotFoundException
import io.tolgee.exceptions.OutOfCreditsException
import io.tolgee.model.Organization
import io.tolgee.model.Project
import io.tolgee.model.UserAccount
import io.tolgee.model.assistant.AssistantConversation
import io.tolgee.model.assistant.AssistantMessage
import io.tolgee.model.assistant.AssistantToolCall
import io.tolgee.model.assistant.AssistantToolCall.Status
import io.tolgee.model.assistant.AssistantUsage
import io.tolgee.repository.assistant.AssistantConversationRepository
import io.tolgee.repository.assistant.AssistantUsageRepository
import io.tolgee.security.authentication.AuthenticationFacade
import io.tolgee.service.organization.OrganizationService
import io.tolgee.service.project.ProjectService
import io.tolgee.service.security.SecurityService
import io.tolgee.util.Logging
import io.tolgee.util.executeInNewTransaction
import io.tolgee.util.logger
import io.tolgee.util.tryUntilItDoesntBreakConstraint
import jakarta.persistence.EntityManager
import jakarta.servlet.http.HttpServletRequest
import org.springframework.beans.factory.annotation.Qualifier
import org.springframework.context.ApplicationContext
import org.springframework.dao.OptimisticLockingFailureException
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor
import org.springframework.stereotype.Service
import org.springframework.transaction.PlatformTransactionManager
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.concurrent.Semaphore

@Service
class AssistantService(
  private val conversationRepository: AssistantConversationRepository,
  private val usageRepository: AssistantUsageRepository,
  private val llmProviderService: LlmProviderService,
  private val toolRunner: AssistantToolRunner,
  private val promptBuilder: AssistantPromptBuilder,
  private val organizationService: OrganizationService,
  private val projectService: ProjectService,
  private val securityService: SecurityService,
  private val authenticationFacade: AuthenticationFacade,
  private val applicationContext: ApplicationContext,
  private val transactionManager: PlatformTransactionManager,
  private val entityManager: EntityManager,
  private val tolgeeProperties: TolgeeProperties,
  private val currentDateProvider: CurrentDateProvider,
  @Qualifier("streamingAsyncExecutor")
  streamingExecutor: ThreadPoolTaskExecutor,
) : Logging {
  // shortcut: turns share the streaming executor and are capped to leave one thread free, give assistant turns their own executor when usage grows
  private val turnPermits = Semaphore(maxOf(1, streamingExecutor.maxPoolSize - 1))

  fun getInfo(organizationId: Long): AssistantInfo {
    val cap = tolgeeProperties.llm.assistantUserMonthlyCredits
    val providers = llmProviderService.getChatProviders(organizationId)
    return AssistantInfo(
      enabled = tolgeeProperties.llm.enabled != false && providers.isNotEmpty(),
      providers = providers,
      usedCredits = usedCentsThisMonth(authenticationFacade.authenticatedUser.id, organizationId) / 100,
      creditLimit = cap.takeIf { it >= 0 },
    )
  }

  fun getConversations(
    organizationId: Long,
    pageable: Pageable,
  ): Page<AssistantConversationListItem> =
    conversationRepository.findListItems(
      authenticationFacade.authenticatedUser.id,
      organizationId,
      pageable,
    )

  fun validate(
    organizationId: Long,
    request: AssistantMessageRequest,
  ) {
    if ((request.message == null) == (request.approval == null)) {
      throw BadRequestException(Message.REQUEST_VALIDATION_ERROR, listOf("message", "approval"))
    }
    if (request.message?.isBlank() == true) {
      throw BadRequestException(Message.REQUEST_VALIDATION_ERROR, listOf("message"))
    }
    request.provider?.let { checkProvider(organizationId, it) }
    request.projectId?.let { checkProject(organizationId, it) }
    val conversation = request.conversationId?.let { findOwnConversation(organizationId, it) }
    val approval = request.approval ?: return
    if (conversation?.pendingCall()?.id != approval.toolCallId) {
      throw BadRequestException(Message.REQUEST_VALIDATION_ERROR, listOf("approval"))
    }
  }

  /** Runs on the stream's writer thread with the caller's SecurityContext set and no transaction open. */
  fun runTurn(
    organizationId: Long,
    request: AssistantMessageRequest,
    httpRequest: HttpServletRequest,
    emit: (AssistantEvent) -> Unit,
  ) {
    try {
      if (!turnPermits.tryAcquire()) return emit(AssistantEvent.Error("server_busy"))
      try {
        Turn(organizationId, request, httpRequest, emit).run()
      } finally {
        turnPermits.release()
      }
    } catch (e: OptimisticLockingFailureException) {
      emit(AssistantEvent.Error("conversation_busy"))
    } catch (e: IOException) {
      // ClientAbortException and AsyncRequestNotUsableException: the client went away, nobody can read an error event
      logger.debug("Assistant stream closed by the client", e)
    } catch (e: Exception) {
      logger.error("Assistant turn failed", e)
      Sentry.captureException(e)
      emit(AssistantEvent.Error("internal_error"))
    }
  }

  private fun checkProject(
    organizationId: Long,
    projectId: Long,
  ) {
    if (projectService.findDto(projectId)?.organizationOwnerId != organizationId) {
      throw NotFoundException(Message.PROJECT_NOT_FOUND)
    }
    securityService.checkAnyProjectPermission(projectId)
  }

  private fun checkProvider(
    organizationId: Long,
    provider: String,
  ) {
    if (llmProviderService.getChatProviders(organizationId).none { it.name == provider }) {
      throw BadRequestException(Message.REQUEST_VALIDATION_ERROR, listOf("provider"))
    }
  }

  fun findOwnConversation(
    organizationId: Long,
    conversationId: Long,
  ): AssistantConversation =
    conversationRepository.findByIdAndUserAccountIdAndOrganizationId(
      conversationId,
      authenticationFacade.authenticatedUser.id,
      organizationId,
    ) ?: throw NotFoundException()

  private fun AssistantConversation.pendingCall(): AssistantToolCall? =
    messages.lastOrNull()?.toolCalls?.find { it.status == Status.PENDING_APPROVAL }

  private fun needsApproval(name: String): Boolean {
    if (name in ALWAYS_APPROVAL_TOOLS) return true
    val tool = toolRunner.find(name) ?: return false
    return tool.destructive && tool.name !in NO_APPROVAL_DESTRUCTIVE_TOOLS
  }

  private inner class Turn(
    private val organizationId: Long,
    private val request: AssistantMessageRequest,
    private val httpRequest: HttpServletRequest,
    private val emit: (AssistantEvent) -> Unit,
  ) {
    private val user = authenticationFacade.authenticatedUser
    private lateinit var conversation: AssistantConversation
    private lateinit var provider: String
    private var projectId: Long? = null
    private var executedCalls = 0
    private val deadline = currentDateProvider.date.time + TURN_TIME_BUDGET_MS

    fun run() {
      if (tolgeeProperties.llm.enabled == false) return emit(AssistantEvent.Error("not_enabled"))
      val providers = llmProviderService.getChatProviders(organizationId)
      if (providers.isEmpty()) return emit(AssistantEvent.Error("not_enabled"))
      conversation = loadOrCreateConversation()
      provider = request.provider ?: conversation.provider ?: providers.first().name
      val message = request.message
      projectId =
        when (message) {
          null -> conversation.project?.id
          else -> request.projectId
        }
      save {
        it.provider = provider
        if (message != null) {
          it.project = projectId?.let { id -> entityManager.getReference(Project::class.java, id) }
        }
      }
      emit(AssistantEvent.Conversation(conversation.id, conversation.title))

      if (message != null) {
        conversation.messages.closeEarlierTurns()
        addUserMessage(message)
        return loop()
      }
      if (applyApproval(request.approval!!) == NextStep.TURN_ENDED) return
      loop()
    }

    private fun loadOrCreateConversation(): AssistantConversation {
      val id =
        request.conversationId ?: return AssistantConversation().apply { title = titleFrom(request.message.orEmpty()) }
      return executeInNewTransaction(transactionManager) { findOwnConversation(organizationId, id) }
    }

    private fun addUserMessage(message: String) {
      conversation.messages.add(AssistantMessage(AssistantMessage.Role.USER, message))
      save()
    }

    private fun applyApproval(approval: AssistantApproval): NextStep {
      val pending = conversation.pendingCall()
      if (pending?.id != approval.toolCallId) {
        emit(AssistantEvent.Error("conversation_busy"))
        return NextStep.TURN_ENDED
      }
      when (approval.approved) {
        true -> execute(pending)
        false -> updateCall(pending.id) { it.copy(status = Status.DECLINED, result = "The user declined this action.") }
      }
      return runQueuedCalls()
    }

    private fun loop() {
      val system =
        promptBuilder.build(
          organizationService.findDto(organizationId) ?: throw NotFoundException(),
          projectId?.let { projectService.findDto(it) },
          user,
          httpRequest,
        )
      val tools = toolRunner.tools.map { LlmToolDefinition(it.name, it.description, it.inputSchema) }

      while (true) {
        if (isOverTimeBudget()) return emit(AssistantEvent.Error("time_limit"))
        if (isCapReached()) return emit(AssistantEvent.Error("cap_reached"))
        val model = callModelAndCharge(system, tools) ?: return
        val calls =
          model.result.toolCalls.map { call ->
            val title = toolRunner.find(call.name)?.title ?: call.name
            AssistantToolCall(call.id, call.name, title, call.arguments, Status.QUEUED)
          }
        conversation.messages.add(AssistantMessage(AssistantMessage.Role.ASSISTANT, model.result.text, calls))
        save()
        model.clientGone?.let { throw it }
        emit(AssistantEvent.Text(model.result.text.orEmpty()))
        if (calls.isEmpty()) return emit(AssistantEvent.Done)
        if (runQueuedCalls() == NextStep.TURN_ENDED) return
      }
    }

    /** Null after emitting the error that ends the turn. */
    private fun callModelAndCharge(
      system: String,
      tools: List<LlmToolDefinition>,
    ): ModelCall? {
      try {
        applicationContext.publishEvent(
          OnBeforeMachineTranslationEvent(this, organizationId, setOf(MtServiceType.PROMPT), setOf(provider)),
        )
      } catch (e: OutOfCreditsException) {
        emit(AssistantEvent.Error("out_of_credits"))
        return null
      }
      var clientGone: IOException? = null
      val result =
        try {
          llmProviderService.callChat(
            organizationId,
            provider,
            LlmChatParams(system, conversation.messages.toLlmMessages(), tools),
            listOf(LLM_READ_TIMEOUT_SECONDS),
          ) { text ->
            if (currentDateProvider.date.time > deadline + STREAM_OVERRUN_MS) throw StreamPastDeadline()
            if (clientGone != null) return@callChat
            try {
              emit(AssistantEvent.TextDelta(text))
            } catch (e: IOException) {
              // the call keeps reading to its end so its usage is charged below
              clientGone = e
            }
          }
        } catch (e: Exception) {
          if (generateSequence<Throwable>(e) { it.cause }.any { it is StreamPastDeadline }) {
            emit(AssistantEvent.Error("time_limit"))
            return null
          }
          logger.error("Assistant LLM call failed", e)
          emit(AssistantEvent.Error("llm_error"))
          return null
        }
      applicationContext.publishEvent(OnAfterMachineTranslationEvent(this, organizationId, result.price))
      addUsage(result.price)
      return ModelCall(result, clientGone)
    }

    private fun runQueuedCalls(): NextStep {
      while (true) {
        val call =
          conversation.messages
            .last()
            .toolCalls
            .find { it.status == Status.QUEUED } ?: return NextStep.CALL_MODEL
        if (needsApproval(call.name)) {
          emit(AssistantEvent.ApprovalRequired(updateCall(call.id) { it.copy(status = Status.PENDING_APPROVAL) }))
          emit(AssistantEvent.Done)
          return NextStep.TURN_ENDED
        }
        if (executedCalls >= MAX_TOOL_CALLS_PER_TURN) {
          emit(AssistantEvent.Error("tool_limit"))
          return NextStep.TURN_ENDED
        }
        if (isOverTimeBudget()) {
          emit(AssistantEvent.Error("time_limit"))
          return NextStep.TURN_ENDED
        }
        execute(call)
      }
    }

    private fun execute(call: AssistantToolCall) {
      // the version bump of this save makes a concurrent contender fail with conversation_busy before running it
      emit(AssistantEvent.ToolStarted(updateCall(call.id) { it.copy(status = Status.RUNNING) }))
      val result = toolRunner.run(httpRequest, organizationId, call.name, call.arguments)
      executedCalls++
      val status =
        when (result.isError) {
          true -> Status.ERROR
          false -> Status.DONE
        }
      val text = result.text.cutTo(MAX_TOOL_RESULT_LENGTH, "truncated")
      emit(AssistantEvent.ToolFinished(updateCall(call.id) { it.copy(status = status, result = text) }))
    }

    private fun isOverTimeBudget(): Boolean = currentDateProvider.date.time > deadline

    private fun updateCall(
      id: String,
      change: (AssistantToolCall) -> AssistantToolCall,
    ): AssistantToolCall {
      val index = conversation.messages.indexOfLast { message -> message.toolCalls.any { it.id == id } }
      val message = conversation.messages[index]
      val updated = change(message.toolCalls.first { it.id == id })
      conversation.messages[index] =
        message.copy(toolCalls = message.toolCalls.map { call -> updated.takeIf { call.id == id } ?: call })
      save()
      return updated
    }

    private fun save(change: (AssistantConversation) -> Unit = {}) {
      conversation =
        executeInNewTransaction(transactionManager) {
          if (conversation.id == 0L) {
            conversation.userAccount = entityManager.getReference(UserAccount::class.java, user.id)
            conversation.organization = entityManager.getReference(Organization::class.java, organizationId)
          }
          change(conversation)
          conversationRepository.save(conversation)
        }
    }

    private fun isCapReached(): Boolean {
      val cap = tolgeeProperties.llm.assistantUserMonthlyCredits
      if (cap < 0) return false
      return usedCentsThisMonth(user.id, organizationId) >= cap * 100
    }

    // shortcut: concurrent turns of one user can lose an increment, lock the row if the cap must be exact
    private fun addUsage(price: Int) {
      tryUntilItDoesntBreakConstraint {
        executeInNewTransaction(transactionManager) {
          val usage =
            usageRepository.findByUserAccountIdAndOrganizationIdAndPeriod(user.id, organizationId, period())
              ?: AssistantUsage().apply {
                userAccount = entityManager.getReference(UserAccount::class.java, user.id)
                organization = entityManager.getReference(Organization::class.java, organizationId)
                period = period()
              }
          usage.creditsInCents += price
          usageRepository.save(usage)
        }
      }
    }
  }

  /** TURN_ENDED: the event that ends the turn was already emitted. */
  private enum class NextStep { CALL_MODEL, TURN_ENDED }

  class AssistantInfo(
    val enabled: Boolean,
    val providers: List<LlmProviderDto>,
    val usedCredits: Long,
    val creditLimit: Long?,
  )

  private class StreamPastDeadline : RuntimeException()

  private class ModelCall(
    val result: LlmChatResult,
    val clientGone: IOException?,
  )

  private fun usedCentsThisMonth(
    userId: Long,
    organizationId: Long,
  ): Long =
    usageRepository.findByUserAccountIdAndOrganizationIdAndPeriod(userId, organizationId, period())?.creditsInCents ?: 0

  private fun period() = SimpleDateFormat("yyyy-MM").format(currentDateProvider.date)

  companion object {
    private const val MAX_TOOL_CALLS_PER_TURN = 15
    private const val MAX_TOOL_RESULT_LENGTH = 20_000
    private val ALWAYS_APPROVAL_TOOLS = setOf("machine_translate", "set_translation_state")
    private const val MAX_TITLE_LENGTH = 60

    private fun titleFrom(message: String) =
      when (message.length > MAX_TITLE_LENGTH) {
        true -> message.take(MAX_TITLE_LENGTH - 1) + "…"
        false -> message
      }

    // budget + STREAM_OVERRUN_MS stays below spring.mvc.async.request-timeout (180 s), which interrupts the writer thread;
    // a call that sends nothing is bounded only by the read timeout, the gap allowed between two received bytes
    private const val TURN_TIME_BUDGET_MS = 110_000L
    private const val STREAM_OVERRUN_MS = 50_000L
    private const val LLM_READ_TIMEOUT_SECONDS = 60
    private val NO_APPROVAL_DESTRUCTIVE_TOOLS =
      setOf(
        "set_translation",
        "update_key",
        "accept_suggestion",
        "decline_suggestion",
        "store_big_meta",
      )
  }
}
