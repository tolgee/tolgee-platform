package io.tolgee.mcp.tools

import io.tolgee.api.v2.controllers.NamespaceController
import io.tolgee.api.v2.controllers.NamespacesFacade
import io.tolgee.mcp.McpRequestContext
import io.tolgee.mcp.McpToolsProvider
import io.tolgee.mcp.buildSpec
import org.springframework.data.domain.PageRequest
import org.springframework.data.domain.Sort
import org.springframework.stereotype.Component
import tools.jackson.databind.ObjectMapper

@Component
class NamespaceMcpTools(
  private val mcpRequestContext: McpRequestContext,
  private val namespacesFacade: NamespacesFacade,
  private val objectMapper: ObjectMapper,
) : McpToolsProvider {
  private val listNamespacesSpec = buildSpec(NamespaceController::getAllNamespaces, "list_namespaces")

  override fun register(registrar: McpToolRegistrar) {
    registrar.addTool(
      "list_namespaces",
      "List namespaces",
      McpToolEffect.READ_ONLY,
      "List the namespaces of a Tolgee project. Namespaces organize translation keys into " +
        "logical groups (e.g. by feature, page, or module). Keys without a namespace have namespace null. " +
        "Returns up to 1000 results per page.",
      toolSchema {
        projectId()
        number("page", "Optional: page number (0-based, default 0)")
      },
      spec = listNamespacesSpec,
      output =
        pagedOutputSchema("The namespaces of this page") {
          number("id", "ID of the namespace")
          string("name", "Name of the namespace")
        },
    ) { request ->
      mcpRequestContext.executeAs(listNamespacesSpec, request.arguments.getProjectId()) {
        val namespaces =
          namespacesFacade.getAllInProject(
            PageRequest.of(request.arguments.getInt("page") ?: 0, 1000, Sort.by("name")),
            null,
          )
        val result = pagedResponse(namespaces) { ns -> mapOf("id" to ns.id, "name" to ns.name) }
        textResult(objectMapper.writeValueAsString(result))
      }
    }
  }
}
