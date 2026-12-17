package io.tolgee.mcp.tools

import io.modelcontextprotocol.server.McpStatelessServerFeatures
import io.modelcontextprotocol.server.McpStatelessSyncServer
import io.modelcontextprotocol.spec.McpError
import io.modelcontextprotocol.spec.McpSchema
import io.modelcontextprotocol.spec.McpSchema.CallToolResult
import io.modelcontextprotocol.spec.McpSchema.JsonSchema
import io.modelcontextprotocol.spec.McpSchema.TextContent
import io.tolgee.constants.Message
import io.tolgee.exceptions.BadRequestException
import io.tolgee.exceptions.ExceptionWithCode
import io.tolgee.mcp.RegisteredMcpTool
import io.tolgee.mcp.ToolEndpointSpec
import org.springframework.data.domain.Page

fun textResult(text: String): CallToolResult {
  return CallToolResult
    .builder()
    .content(listOf(TextContent(text)))
    .isError(false)
    .build()
}

fun errorResult(message: String): CallToolResult {
  return CallToolResult
    .builder()
    .content(listOf(TextContent(message)))
    .isError(true)
    .build()
}

enum class McpToolEffect(
  val readOnly: Boolean,
  val destructive: Boolean,
) {
  READ_ONLY(readOnly = true, destructive = false),
  ADDITIVE(readOnly = false, destructive = false),
  DESTRUCTIVE(readOnly = false, destructive = true),
}

/** Collects the tools of every [io.tolgee.mcp.McpToolsProvider]; see [io.tolgee.mcp.McpToolRegistry]. */
class McpToolRegistrar {
  val tools = mutableListOf<RegisteredMcpTool>()

  fun addTool(
    name: String,
    title: String,
    effect: McpToolEffect,
    description: String,
    schema: JsonSchema,
    spec: ToolEndpointSpec,
    openWorld: Boolean = false,
    assistantOnly: Boolean = false,
    handler: (McpSchema.CallToolRequest) -> CallToolResult,
  ) {
    val tool =
      McpSchema.Tool
        .builder()
        .name(name)
        .title(title)
        .description(description)
        .inputSchema(schema)
        .annotations(
          McpSchema.ToolAnnotations
            .builder()
            .title(title)
            .readOnlyHint(effect.readOnly)
            .destructiveHint(effect.destructive)
            .openWorldHint(openWorld)
            .build(),
        ).build()

    tools += RegisteredMcpTool(tool, effect, spec, handler, assistantOnly)
  }
}

/**
 * Adds [tools] to one MCP server. The server for OAuth clients ([oauthOnly]) skips every tool whose spec refuses an
 * OAuth token, so such a client is never offered a tool it cannot run. Tools marked assistantOnly are never added:
 * only the in-app assistant offers them.
 */
internal fun addToolsToServer(
  server: McpStatelessSyncServer,
  tools: List<RegisteredMcpTool>,
  oauthOnly: Boolean,
) {
  tools.filter { !it.assistantOnly && (!oauthOnly || it.spec.isAvailableToOAuth) }.forEach { registered ->
    server.addTool(
      McpStatelessServerFeatures.SyncToolSpecification(registered.tool) { _, request ->
        withNonNullErrorMessage { registered.handler(request) }
      },
    )
  }
}

private fun <T> withNonNullErrorMessage(block: () -> T): T {
  try {
    return block()
  } catch (e: Exception) {
    if (e.message != null) throw e
    throw McpError
      .builder(McpSchema.ErrorCodes.INTERNAL_ERROR)
      .message((e as? ExceptionWithCode)?.code ?: e.javaClass.name)
      .data(McpError.aggregateExceptionMessages(e))
      .build()
  }
}

fun <T : Any> pagedResponse(
  page: Page<T>,
  mapper: (T) -> Any?,
): Map<String, Any?> =
  mapOf(
    "items" to page.content.map(mapper),
    "page" to page.number,
    "totalPages" to page.totalPages,
    "totalItems" to page.totalElements,
  )

fun Map<String, Any?>.getProjectId(): Long? = getLong("projectId")

private fun missingParam(key: String): Nothing =
  throw BadRequestException(Message.REQUEST_VALIDATION_ERROR, listOf(key))

fun Map<String, Any?>.getLong(key: String): Long? = (this[key] as? Number)?.toLong()

fun Map<String, Any?>.requireLong(key: String): Long = getLong(key) ?: missingParam(key)

fun Map<String, Any?>.getString(key: String): String? = this[key] as? String

fun Map<String, Any?>.requireString(key: String): String = getString(key) ?: missingParam(key)

fun Map<String, Any?>.getInt(key: String): Int? = (this[key] as? Number)?.toInt()

fun Map<String, Any?>.getBoolean(key: String): Boolean? = this[key] as? Boolean

@Suppress("UNCHECKED_CAST")
fun Map<String, Any?>.getStringList(key: String): List<String>? = this[key] as? List<String>

fun Map<String, Any?>.requireStringList(key: String): List<String> = getStringList(key) ?: missingParam(key)

@Suppress("UNCHECKED_CAST")
fun Map<String, Any?>.getStringMap(key: String): Map<String, String?>? = this[key] as? Map<String, String?>

fun Map<String, Any?>.requireStringMap(key: String): Map<String, String?> = getStringMap(key) ?: missingParam(key)

@Suppress("UNCHECKED_CAST")
fun Map<String, Any?>.getList(key: String): List<Map<String, Any?>>? = this[key] as? List<Map<String, Any?>>

fun Map<String, Any?>.requireList(key: String): List<Map<String, Any?>> = getList(key) ?: missingParam(key)

/** Reads the `keys` argument of shape `[{name, namespace?}]` as (name, namespace) pairs. */
fun Map<String, Any?>.requireKeyRefs(): List<Pair<String, String?>> =
  requireList("keys").map { it.requireString("name") to it.getString("namespace") }

@Suppress("UNCHECKED_CAST")
fun Map<String, Any?>.getLongList(key: String): List<Long>? =
  (this[key] as? List<*>)?.mapNotNull { (it as? Number)?.toLong() }
