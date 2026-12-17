package io.tolgee.ee.api.v2.controllers

import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import io.tolgee.dtos.AssistantConversationListItem
import io.tolgee.ee.api.v2.hateoas.assemblers.AssistantConversationSimpleModelAssembler
import io.tolgee.ee.api.v2.hateoas.model.assistant.AssistantConversationModel
import io.tolgee.ee.api.v2.hateoas.model.assistant.AssistantConversationSimpleModel
import io.tolgee.ee.api.v2.hateoas.model.assistant.AssistantInfoModel
import io.tolgee.ee.api.v2.hateoas.model.assistant.AssistantProviderModel
import io.tolgee.ee.data.assistant.AssistantMessageRequest
import io.tolgee.ee.service.assistant.AssistantService
import io.tolgee.model.enums.OrganizationRoleType
import io.tolgee.security.authorization.RequiresOrganizationRole
import io.tolgee.util.Logging
import io.tolgee.util.StreamingResponseBodyProvider
import io.tolgee.util.disableAccelBuffering
import io.tolgee.util.logger
import jakarta.persistence.EntityManagerFactory
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.springdoc.core.annotations.ParameterObject
import org.springframework.data.domain.Pageable
import org.springframework.data.web.PagedResourcesAssembler
import org.springframework.hateoas.PagedModel
import org.springframework.http.MediaType
import org.springframework.http.ResponseEntity
import org.springframework.orm.jpa.EntityManagerFactoryUtils
import org.springframework.orm.jpa.EntityManagerHolder
import org.springframework.transaction.support.TransactionSynchronizationManager
import org.springframework.web.bind.annotation.CrossOrigin
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody
import tools.jackson.databind.ObjectMapper
import java.io.OutputStreamWriter

@RestController
@CrossOrigin(origins = ["*"])
@RequestMapping(value = ["/v2/organizations/{organizationId:[0-9]+}/assistant"])
@Tag(name = "AI assistant")
class AssistantController(
  private val assistantService: AssistantService,
  private val objectMapper: ObjectMapper,
  private val entityManagerFactory: EntityManagerFactory,
  private val conversationAssembler: AssistantConversationSimpleModelAssembler,
  private val pagedAssembler: PagedResourcesAssembler<AssistantConversationListItem>,
) : Logging {
  @GetMapping("/info")
  @RequiresOrganizationRole(OrganizationRoleType.MEMBER)
  @Operation(summary = "Get AI assistant availability, providers and the caller's usage")
  fun getAssistantInfo(
    @PathVariable organizationId: Long,
  ): AssistantInfoModel {
    val info = assistantService.getInfo(organizationId)
    return AssistantInfoModel(
      enabled = info.enabled,
      providers = info.providers.map { AssistantProviderModel(it.name, it.type) },
      usedCredits = info.usedCredits,
      creditLimit = info.creditLimit,
    )
  }

  @GetMapping("/conversations")
  @RequiresOrganizationRole(OrganizationRoleType.MEMBER)
  @Operation(summary = "List the caller's AI assistant conversations, newest first")
  fun getConversations(
    @PathVariable organizationId: Long,
    @ParameterObject pageable: Pageable,
  ): PagedModel<AssistantConversationSimpleModel> =
    pagedAssembler.toModel(assistantService.getConversations(organizationId, pageable), conversationAssembler)

  @GetMapping("/conversations/{conversationId:[0-9]+}")
  @RequiresOrganizationRole(OrganizationRoleType.MEMBER)
  @Operation(summary = "Get one of the caller's AI assistant conversations")
  fun getConversation(
    @PathVariable organizationId: Long,
    @PathVariable conversationId: Long,
  ): AssistantConversationModel {
    val conversation = assistantService.findOwnConversation(organizationId, conversationId)
    return AssistantConversationModel(
      conversation.id,
      conversation.title,
      conversation.project?.id,
      conversation.provider,
      conversation.messages,
    )
  }

  @PostMapping("/messages", produces = [MediaType.APPLICATION_NDJSON_VALUE])
  @RequiresOrganizationRole(OrganizationRoleType.MEMBER)
  @Operation(
    summary = "Send a message to the AI assistant",
    description = "Runs one assistant turn and streams its events as NDJSON",
  )
  fun sendMessage(
    @PathVariable organizationId: Long,
    @RequestBody request: AssistantMessageRequest,
    httpRequest: HttpServletRequest,
    httpResponse: HttpServletResponse,
  ): ResponseEntity<StreamingResponseBody> {
    assistantService.validate(organizationId, request)
    // Browsers hold back a response without a Content-Type until it ends; `produces` alone does not set it here.
    return ResponseEntity.ok().contentType(MediaType.APPLICATION_NDJSON).disableAccelBuffering().body(
      StreamingResponseBody { outputStream ->
        httpRequest.setAttribute(StreamingResponseBodyProvider.STREAM_STARTED_ATTRIBUTE, true)
        val writer = OutputStreamWriter(outputStream)
        withoutOpenInViewEntityManager {
          assistantService.runTurn(organizationId, request, httpRequest) { writeNdJsonEvent(writer, httpResponse, it) }
        }
      },
    )
  }

  /**
   * Open-in-view binds the request's EntityManager (holding a connection) to this thread for the whole stream.
   * It is closed here; the holder is rebound at the end because the async interceptor unbinds it afterwards.
   */
  private fun withoutOpenInViewEntityManager(block: () -> Unit) {
    val openInViewHolder =
      TransactionSynchronizationManager.getResource(entityManagerFactory)?.also {
        TransactionSynchronizationManager.unbindResource(entityManagerFactory)
        EntityManagerFactoryUtils.closeEntityManager((it as EntityManagerHolder).entityManager)
      }
    try {
      block()
    } finally {
      openInViewHolder?.let { TransactionSynchronizationManager.bindResource(entityManagerFactory, it) }
    }
  }

  private fun writeNdJsonEvent(
    writer: OutputStreamWriter,
    httpResponse: HttpServletResponse,
    event: Any,
  ) {
    writer.write(objectMapper.writeValueAsString(event) + "\n")
    // Spring passes a StreamUtils.NonFlushingOutputStream here: flushing the writer alone sends nothing until the end
    val flush = {
      writer.flush()
      httpResponse.flushBuffer()
    }
    try {
      flush()
    } catch (e: ConcurrentModificationException) {
      logger.error("Error while streaming to client, bug in spring-security/issues/9175: ${e.message}", e)
      flush()
    }
  }
}
