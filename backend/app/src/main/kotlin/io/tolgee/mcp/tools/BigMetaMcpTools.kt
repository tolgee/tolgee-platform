package io.tolgee.mcp.tools

import io.tolgee.api.v2.controllers.BigMetaController
import io.tolgee.api.v2.controllers.BigMetaFacade
import io.tolgee.dtos.BigMetaDto
import io.tolgee.mcp.McpRequestContext
import io.tolgee.mcp.McpToolsProvider
import io.tolgee.mcp.buildSpec
import io.tolgee.util.executeInNewTransaction
import org.springframework.stereotype.Component
import org.springframework.transaction.PlatformTransactionManager
import tools.jackson.databind.ObjectMapper

@Component
class BigMetaMcpTools(
  private val mcpRequestContext: McpRequestContext,
  private val bigMetaFacade: BigMetaFacade,
  private val objectMapper: ObjectMapper,
  private val transactionManager: PlatformTransactionManager,
) : McpToolsProvider {
  private val storeBigMetaSpec = buildSpec(BigMetaController::store, "store_big_meta")

  override fun register(registrar: McpToolRegistrar) {
    registrar.addTool(
      "store_big_meta",
      "Store key relationships",
      McpToolEffect.IDEMPOTENT_WRITE,
      "Store key relationships so Tolgee can use translations of related keys as context during machine translation, " +
        "producing more consistent results. Keys that appear near each other in source code " +
        "(e.g. on the same page or component) should be stored as related.",
      toolSchema {
        projectId()
        arrayOfObjectArrays(
          "relatedKeysInOrder",
          "Groups of keys that appear together, each group an array of keys in the order they appear " +
            "(e.g. one group per screen or component), the same shape as in create_keys. " +
            "Keys in different groups are not related to each other.",
          required = true,
        ) {
          string("keyName", "Key name", required = true)
          string("namespace", "Optional: key namespace")
        }
        string("branch", "Optional: branch name")
      },
      spec = storeBigMetaSpec,
      output =
        outputSchema {
          boolean("stored", "Always true")
          number("keyCount", "Number of keys in the stored groups")
        },
      legacyArguments = ::legacyFlatListAsGroup,
    ) { request ->
      mcpRequestContext.executeAs(storeBigMetaSpec, request.arguments.getProjectId()) {
        val branch = request.arguments.getString("branch")
        val groups =
          request.arguments
            .getListOfLists("relatedKeysInOrder")
            .orEmpty()
            .map { parseRelatedKeysInOrder(it, branch) }
        executeInNewTransaction(transactionManager) {
          groups.forEach { bigMetaFacade.store(BigMetaDto().apply { relatedKeysInOrder = it }) }
          textResult(
            objectMapper.writeValueAsString(mapOf("stored" to true, "keyCount" to groups.sumOf { it.size })),
          )
        }
      }
    }
  }

  private fun legacyFlatListAsGroup(arguments: Map<String, Any?>): Map<String, Any?> {
    val items = arguments["relatedKeysInOrder"] as? List<*> ?: return arguments
    if (items.isEmpty() || items.any { it is List<*> }) return arguments
    return arguments + ("relatedKeysInOrder" to listOf(items))
  }
}
