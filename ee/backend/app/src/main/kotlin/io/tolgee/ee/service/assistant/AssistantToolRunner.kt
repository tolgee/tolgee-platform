package io.tolgee.ee.service.assistant

import io.tolgee.component.ActivityHolderProvider
import io.tolgee.component.agentTools.AgentTool
import io.tolgee.component.agentTools.AgentToolRegistry
import io.tolgee.component.agentTools.AgentToolResult
import io.tolgee.ee.service.glossary.GlossaryService
import io.tolgee.exceptions.ExceptionWithCode
import io.tolgee.service.project.ProjectService
import io.tolgee.util.Logging
import io.tolgee.util.logger
import jakarta.persistence.EntityManagerFactory
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletRequestWrapper
import org.springframework.orm.jpa.EntityManagerFactoryUtils
import org.springframework.orm.jpa.EntityManagerHolder
import org.springframework.stereotype.Component
import org.springframework.transaction.support.TransactionSynchronizationManager
import org.springframework.web.context.request.RequestContextHolder
import org.springframework.web.context.request.ServletRequestAttributes
import java.util.Collections
import java.util.Enumeration

@Component
class AssistantToolRunner(
  private val agentToolRegistry: AgentToolRegistry,
  private val assistantEeTools: AssistantEeTools,
  private val activityHolderProvider: ActivityHolderProvider,
  private val entityManagerFactory: EntityManagerFactory,
  private val projectService: ProjectService,
  private val glossaryService: GlossaryService,
) : Logging {
  val tools: List<AgentTool> by lazy { agentToolRegistry.tools + assistantEeTools.tools }

  fun find(name: String): AgentTool? = tools.find { it.name == name }

  /** Runs on the stream's writer thread, which must already carry the caller's SecurityContext. */
  fun run(
    request: HttpServletRequest,
    organizationId: Long,
    name: String,
    arguments: Map<String, Any?>,
  ): AgentToolResult {
    val tool = find(name) ?: return AgentToolResult("Unknown tool: $name", isError = true)
    return try {
      inIsolatedRequestScope(request) {
        checkArgumentsInOrganization(organizationId, arguments)
        tool.call(scopedToOrganization(organizationId, tool, arguments))
      }
    } catch (e: Exception) {
      logger.debug("Assistant tool $name failed", e)
      AgentToolResult(e.message ?: (e as? ExceptionWithCode)?.code ?: e.javaClass.simpleName, isError = true)
    }
  }

  private fun <T> inIsolatedRequestScope(
    request: HttpServletRequest,
    block: () -> T,
  ): T {
    val attributes = ServletRequestAttributes(IsolatedAttributesRequest(request))
    val entityManagerHolder = EntityManagerHolder(entityManagerFactory.createEntityManager())
    TransactionSynchronizationManager.bindResource(entityManagerFactory, entityManagerHolder)
    RequestContextHolder.setRequestAttributes(attributes)
    activityHolderProvider.clearThreadLocal()
    try {
      return block()
    } finally {
      try {
        attributes.requestCompleted()
      } finally {
        RequestContextHolder.resetRequestAttributes()
        activityHolderProvider.clearThreadLocal()
        TransactionSynchronizationManager.unbindResource(entityManagerFactory)
        EntityManagerFactoryUtils.closeEntityManager(entityManagerHolder.entityManager)
      }
    }
  }

  /** The turn's organization pays for and provides the model, so a tool may not reach data of another organization. */
  private fun checkArgumentsInOrganization(
    organizationId: Long,
    arguments: Map<String, Any?>,
  ) {
    val projectIds = listOfNotNull(arguments["projectId"]) + (arguments["projectIds"] as? List<*>).orEmpty()
    projectIds.mapNotNull { it.asId() }.forEach { id ->
      if (projectService.findDto(id)?.organizationOwnerId != organizationId) {
        throw IllegalArgumentException("Project $id is not in this organization.")
      }
    }
    val glossaryId = arguments["glossaryId"]?.asId() ?: return
    if (glossaryService.find(organizationId, glossaryId) == null) {
      throw IllegalArgumentException("Glossary $glossaryId is not in this organization.")
    }
  }

  private fun scopedToOrganization(
    organizationId: Long,
    tool: AgentTool,
    arguments: Map<String, Any?>,
  ): Map<String, Any?> {
    val properties = tool.inputSchema["properties"] as? Map<*, *> ?: return arguments
    if (!properties.containsKey("organizationId")) return arguments
    return arguments + ("organizationId" to organizationId)
  }

  private fun Any?.asId(): Long? = this?.toString()?.toBigDecimalOrNull()?.toLong()

  /** Request-scoped beans live in request attributes, so own attributes give each call fresh beans. */
  private class IsolatedAttributesRequest(
    request: HttpServletRequest,
  ) : HttpServletRequestWrapper(request) {
    private val attributes = mutableMapOf<String, Any>()

    override fun getAttribute(name: String): Any? = attributes[name]

    override fun getAttributeNames(): Enumeration<String> = Collections.enumeration(attributes.keys.toList())

    override fun setAttribute(
      name: String,
      o: Any?,
    ) {
      if (o == null) {
        attributes.remove(name)
        return
      }
      attributes[name] = o
    }

    override fun removeAttribute(name: String) {
      attributes.remove(name)
    }
  }
}
