package io.tolgee.mcp.tools

import io.modelcontextprotocol.json.McpJsonDefaults
import io.modelcontextprotocol.server.McpStatelessServerFeatures
import io.modelcontextprotocol.server.McpStatelessSyncServer
import io.modelcontextprotocol.spec.McpSchema
import io.modelcontextprotocol.spec.McpSchema.CallToolResult
import io.modelcontextprotocol.spec.McpSchema.JsonSchema
import io.modelcontextprotocol.spec.McpSchema.TextContent
import io.tolgee.api.v2.controllers.keys.KeyFacade
import io.tolgee.constants.Message
import io.tolgee.dtos.RelatedKeyDto
import io.tolgee.dtos.request.KeyInScreenshotPositionDto
import io.tolgee.dtos.request.key.KeyScreenshotDto
import io.tolgee.dtos.request.validators.exceptions.ValidationException
import io.tolgee.exceptions.BadRequestException
import io.tolgee.exceptions.ExceptionWithCode
import io.tolgee.exceptions.ExceptionWithMessage
import io.tolgee.exceptions.NotFoundException
import io.tolgee.exceptions.OutOfCreditsException
import io.tolgee.mcp.McpEndpoint
import io.tolgee.mcp.ToolEndpointSpec
import io.tolgee.model.Screenshot
import io.tolgee.model.key.Key
import io.tolgee.model.key.KeyUsageContextItem
import jakarta.validation.ConstraintViolationException
import org.slf4j.LoggerFactory
import org.springframework.data.domain.Page
import tools.jackson.databind.json.JsonMapper

fun textResult(text: String): CallToolResult {
  return CallToolResult
    .builder()
    .content(listOf(TextContent(text)))
    .isError(false)
    .build()
}

/** The same `code` and `params` a REST error response carries, so an agent can act on the code. */
fun errorResult(
  code: String,
  params: List<Any?>? = null,
): CallToolResult {
  val body = mapOf("code" to code) + if (params.isNullOrEmpty()) emptyMap() else mapOf("params" to params)
  return CallToolResult
    .builder()
    .content(listOf(TextContent(errorJson.writeValueAsString(body))))
    .isError(true)
    .build()
}

private val errorJson = JsonMapper()
private val logger = LoggerFactory.getLogger(McpToolRegistrar::class.java)

/**
 * What a tool does to the data, as the hints an MCP client shows or asks confirmation by.
 * Only [DESTRUCTIVE] removes data for good; a change that history, the trash or the opposite call can undo is a write.
 */
enum class McpToolEffect(
  val readOnly: Boolean,
  val destructive: Boolean,
  val idempotent: Boolean,
) {
  READ_ONLY(readOnly = true, destructive = false, idempotent = true),
  WRITE(readOnly = false, destructive = false, idempotent = false),

  /** A write where calling again with the same arguments changes nothing more. */
  IDEMPOTENT_WRITE(readOnly = false, destructive = false, idempotent = true),
  DESTRUCTIVE(readOnly = false, destructive = true, idempotent = false),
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
  /**
   * @param legacyArguments turns the arguments an older version of the tool took into the ones the schema describes,
   * so prompts written for that version keep working
   */
  fun addTool(
    name: String,
    title: String,
    effect: McpToolEffect,
    description: String,
    schema: JsonSchema,
    spec: ToolEndpointSpec,
    openWorld: Boolean = false,
    legacyArguments: (Map<String, Any?>) -> Map<String, Any?> = { it },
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
            .idempotentHint(effect.idempotent)
            .openWorldHint(openWorld)
            .build(),
        ).build()

    server.addTool(
      McpStatelessServerFeatures.SyncToolSpecification(tool) { _, request ->
        try {
          val arguments = legacyArguments(request.arguments.orEmpty())
          validateArguments(tool, arguments)
          handler(McpSchema.CallToolRequest(request.name, arguments, request.meta))
        } catch (e: Exception) {
          toErrorResult(e)
        }
      },
    )
  }
}

private fun validateArguments(
  tool: McpSchema.Tool,
  arguments: Map<String, Any?>,
) {
  val response = McpJsonDefaults.getSchemaValidator().validate(tool.inputSchema(), arguments)
  if (!response.valid()) throw BadRequestException(Message.REQUEST_VALIDATION_ERROR, listOf(response.errorMessage()))
}

private fun toErrorResult(e: Exception): CallToolResult {
  if (e is ValidationException) {
    val error = e.validationErrors.first()
    return errorResult(error.message.code, error.parameters.toList())
  }
  if (e is ConstraintViolationException) {
    return errorResult(
      Message.REQUEST_VALIDATION_ERROR.code,
      e.constraintViolations.map { "${it.propertyPath}: ${it.message}" },
    )
  }
  if (e is NotFoundException) {
    return errorResult(e.code, (e.resourceId as? Collection<*>)?.toList() ?: listOfNotNull(e.resourceId))
  }
  if (e is ExceptionWithMessage) return errorResult(e.code, e.params)
  if (e is OutOfCreditsException) return errorResult(e.reason.tolgeeMessage.code)
  if (e is ExceptionWithCode) return errorResult(e.code)
  logger.error("MCP tool failed unexpectedly", e)
  return errorResult("unexpected_error_occurred")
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

fun invalidArgument(
  name: String,
  problem: String,
): Nothing = throw BadRequestException(Message.REQUEST_VALIDATION_ERROR, listOf(name, problem))

private fun missingParam(key: String): Nothing = invalidArgument(key, "required")

/** Moves the value of an argument an older version of a tool took to the name the tool takes now. */
fun Map<String, Any?>.renamed(vararg names: Pair<String, String>): Map<String, Any?> =
  names.fold(this) { arguments, (old, new) ->
    if (old !in arguments) return@fold arguments
    arguments - old + (new to (arguments[new] ?: arguments[old]))
  }

fun KeyFacade.get(arguments: Map<String, Any?>): Key =
  get(arguments.requireString("keyName"), arguments.getString("namespace"), arguments.getString("branch"))

fun Map<String, Any?>.getLong(key: String): Long? = (this[key] as? Number)?.toLong()

fun Map<String, Any?>.requireLong(key: String): Long = getLong(key) ?: missingParam(key)

fun Map<String, Any?>.getString(key: String): String? = this[key] as? String

fun Map<String, Any?>.requireString(key: String): String = getString(key) ?: missingParam(key)

fun Map<String, Any?>.getInt(key: String): Int? = (this[key] as? Number)?.toInt()

fun Map<String, Any?>.getBoolean(key: String): Boolean? = this[key] as? Boolean

fun Map<String, Any?>.requireBoolean(key: String): Boolean = getBoolean(key) ?: missingParam(key)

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
