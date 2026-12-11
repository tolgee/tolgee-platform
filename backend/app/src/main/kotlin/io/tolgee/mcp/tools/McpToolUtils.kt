package io.tolgee.mcp.tools

import io.modelcontextprotocol.server.McpStatelessServerFeatures
import io.modelcontextprotocol.server.McpStatelessSyncServer
import io.modelcontextprotocol.spec.McpError
import io.modelcontextprotocol.spec.McpSchema
import io.modelcontextprotocol.spec.McpSchema.CallToolResult
import io.modelcontextprotocol.spec.McpSchema.JsonSchema
import io.modelcontextprotocol.spec.McpSchema.TextContent
import io.tolgee.constants.Message
import io.tolgee.dtos.RelatedKeyDto
import io.tolgee.dtos.request.KeyInScreenshotPositionDto
import io.tolgee.dtos.request.key.KeyScreenshotDto
import io.tolgee.dtos.request.validators.exceptions.ValidationException
import io.tolgee.exceptions.BadRequestException
import io.tolgee.exceptions.ExceptionWithCode
import io.tolgee.mcp.McpEndpoint
import io.tolgee.mcp.ToolEndpointSpec
import io.tolgee.model.Screenshot
import io.tolgee.model.key.KeyUsageContextItem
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

/**
 * Adds tools to one MCP server. The server for OAuth clients ([oauthOnly]) skips every tool whose spec refuses an
 * OAuth token, so such a client is never offered a tool it cannot run.
 */
class McpToolRegistrar(
  private val server: McpStatelessSyncServer,
  private val oauthOnly: Boolean,
  private val endpoint: McpEndpoint,
) {
  fun addTool(
    name: String,
    title: String,
    effect: McpToolEffect,
    description: String,
    schema: JsonSchema,
    spec: ToolEndpointSpec,
    openWorld: Boolean = false,
    handler: (McpSchema.CallToolRequest) -> CallToolResult,
  ) {
    if (!endpoint.offers(name)) return
    if (oauthOnly && !spec.isAvailableToOAuth) return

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

    server.addTool(
      McpStatelessServerFeatures.SyncToolSpecification(tool) { _, request ->
        withNonNullErrorMessage { handler(request) }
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
      .message((e as? ExceptionWithCode)?.code ?: validationErrorMessage(e) ?: e.javaClass.name)
      .data(McpError.aggregateExceptionMessages(e))
      .build()
  }
}

private fun validationErrorMessage(e: Exception): String? {
  if (e !is ValidationException) return null
  return e.validationErrors.joinToString("; ") { (listOf(it.message.code) + it.parameters).joinToString(" ") }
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

fun Map<String, Any?>.requireInt(key: String): Int = getInt(key) ?: missingParam(key)

@Suppress("UNCHECKED_CAST")
fun Map<String, Any?>.getStringList(key: String): List<String>? = this[key] as? List<String>

fun Map<String, Any?>.requireStringList(key: String): List<String> = getStringList(key) ?: missingParam(key)

@Suppress("UNCHECKED_CAST")
fun Map<String, Any?>.getStringMap(key: String): Map<String, String?>? = this[key] as? Map<String, String?>

@Suppress("UNCHECKED_CAST")
fun Map<String, Any?>.getObjectMap(key: String): Map<String, Any?>? = this[key] as? Map<String, Any?>

fun Map<String, Any?>.requireStringMap(key: String): Map<String, String?> = getStringMap(key) ?: missingParam(key)

@Suppress("UNCHECKED_CAST")
fun Map<String, Any?>.getList(key: String): List<Map<String, Any?>>? = this[key] as? List<Map<String, Any?>>

fun Map<String, Any?>.requireList(key: String): List<Map<String, Any?>> = getList(key) ?: missingParam(key)

@Suppress("UNCHECKED_CAST")
fun Map<String, Any?>.getListOfLists(key: String): List<List<Map<String, Any?>>>? =
  this[key] as? List<List<Map<String, Any?>>>

@Suppress("UNCHECKED_CAST")
fun Map<String, Any?>.getLongList(key: String): List<Long>? =
  (this[key] as? List<*>)?.mapNotNull { (it as? Number)?.toLong() }

fun SchemaBuilder.screenshotsField(
  description: String,
  required: Boolean = false,
) {
  objectArray("screenshots", description, required) {
    number("uploadedImageId", "Image ID from get_image_upload_url (recommended) or upload_image", required = true)
    string(
      "description",
      "Recommended: what the screenshot shows (page, component, state, viewport), " +
        "e.g. 'Checkout page, order summary, desktop, collapsed'. " +
        "get_key_screenshots returns it, so you can later pick the screenshot to replace without opening the " +
        "image. Stored on the screenshot and shared by every key using the image. Not shown in the Tolgee UI. " +
        "At most ${Screenshot.DESCRIPTION_MAX_LENGTH} characters.",
    )
    objectArray("positions", "Optional: positions of this key's text in the screenshot") {
      number("x", "X coordinate in pixels", required = true)
      number("y", "Y coordinate in pixels", required = true)
      number("width", "Width in pixels", required = true)
      number("height", "Height in pixels", required = true)
    }
  }
}

fun SchemaBuilder.usageContextField(description: String) {
  objectArray("usageContext", "$description At most ${KeyUsageContextItem.MAX_ITEMS} entries.") {
    string(
      "component",
      "Name of the UI component (or other place in the app) that shows the text. " +
        "At most ${KeyUsageContextItem.COMPONENT_MAX_LEN} characters.",
      required = true,
    )
    string(
      "description",
      "What this text is for in that component, written for a translator who cannot read the code: " +
        "where it appears, what the user is doing there, constraints such as tight space. " +
        "At most ${KeyUsageContextItem.DESCRIPTION_MAX_LEN} characters.",
    )
  }
}

fun parseUsageContext(items: List<Map<String, Any?>>): List<KeyUsageContextItem> =
  items.map {
    KeyUsageContextItem(
      component = it.requireString("component"),
      description = it.getString("description") ?: "",
    )
  }

fun parseRelatedKeysInOrder(
  items: List<Map<String, Any?>>,
  branch: String?,
  defaultNamespace: String? = null,
): MutableList<RelatedKeyDto> =
  items
    .map { item ->
      RelatedKeyDto(
        keyName = item.requireString("keyName"),
        namespace = item.getString("namespace") ?: defaultNamespace,
        branch = branch,
      )
    }.toMutableList()

fun parseScreenshotDtos(screenshots: List<Map<String, Any?>>): List<KeyScreenshotDto> =
  screenshots.map { s ->
    KeyScreenshotDto().apply {
      uploadedImageId = s.requireLong("uploadedImageId")
      description = s.getString("description")
      positions =
        s.getList("positions")?.map { p ->
          KeyInScreenshotPositionDto(
            x = p.requireInt("x"),
            y = p.requireInt("y"),
            width = p.requireInt("width"),
            height = p.requireInt("height"),
          )
        }
    }
  }
