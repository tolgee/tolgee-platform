package io.tolgee.mcp.tools

import io.modelcontextprotocol.json.McpJsonDefaults
import io.modelcontextprotocol.server.McpStatelessServerFeatures
import io.modelcontextprotocol.server.McpStatelessSyncServer
import io.modelcontextprotocol.spec.McpSchema
import io.modelcontextprotocol.spec.McpSchema.CallToolResult
import io.modelcontextprotocol.spec.McpSchema.JsonSchema
import io.modelcontextprotocol.spec.McpSchema.TextContent
import io.tolgee.constants.Message
import io.tolgee.dtos.request.validators.exceptions.ValidationException
import io.tolgee.exceptions.BadRequestException
import io.tolgee.exceptions.ExceptionWithCode
import io.tolgee.exceptions.ExceptionWithMessage
import io.tolgee.exceptions.NotFoundException
import io.tolgee.exceptions.OutOfCreditsException
import io.tolgee.mcp.McpEndpoint
import io.tolgee.mcp.ToolEndpointSpec
import io.tolgee.util.Logging
import io.tolgee.util.logger
import jakarta.validation.ConstraintViolationException
import tools.jackson.databind.ObjectMapper
import kotlin.reflect.typeOf

/**
 * Only [DESTRUCTIVE] removes data for good; a change that history, the trash or the opposite call can undo is a write.
 */
enum class McpToolEffect(
  val readOnly: Boolean,
  val destructive: Boolean,
  val idempotent: Boolean,
) {
  READ_ONLY(readOnly = true, destructive = false, idempotent = true),
  WRITE(readOnly = false, destructive = false, idempotent = false),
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
  private val objectMapper: ObjectMapper,
) : Logging {
  inline fun <reified T : Any> addTool(
    name: String,
    title: String,
    effect: McpToolEffect,
    description: String,
    schema: JsonSchema,
    spec: ToolEndpointSpec,
    openWorld: Boolean = false,
    noinline legacyArguments: (Map<String, Any?>) -> Map<String, Any?> = { it },
    noinline handler: (McpSchema.CallToolRequest) -> T,
  ) = addTool(
    name,
    title,
    effect,
    description,
    schema,
    spec,
    outputSchema(typeOf<T>()),
    openWorld,
    legacyArguments,
    handler,
  )

  @PublishedApi
  internal fun addTool(
    name: String,
    title: String,
    effect: McpToolEffect,
    description: String,
    schema: JsonSchema,
    spec: ToolEndpointSpec,
    output: Map<String, Any?>,
    openWorld: Boolean,
    legacyArguments: (Map<String, Any?>) -> Map<String, Any?>,
    handler: (McpSchema.CallToolRequest) -> Any,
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
        .outputSchema(output)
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
          toResult(handler(McpSchema.CallToolRequest(request.name, arguments, request.meta)))
        } catch (e: Exception) {
          toErrorResult(e)
        }
      },
    )
  }

  private fun toResult(result: Any): CallToolResult {
    val text = objectMapper.writeValueAsString(result)
    return CallToolResult
      .builder()
      .content(listOf(TextContent(text)))
      .isError(false)
      .structuredContent(objectMapper.readValue(text, Map::class.java))
      .build()
  }

  internal fun toErrorResult(e: Exception): CallToolResult {
    // A domain exception can surface only when the transaction commits, wrapped in a
    // TransactionSystemException (for example cannot_modify_disabled_translation from
    // set_translation). Report the wrapped Tolgee error, not a bare unexpected error.
    val error =
      generateSequence<Throwable>(e) { it.cause }
        .take(20)
        .firstOrNull {
          it is ValidationException ||
            it is ConstraintViolationException ||
            it is NotFoundException ||
            it is ExceptionWithMessage ||
            it is OutOfCreditsException ||
            it is ExceptionWithCode
        }
    if (error is ValidationException) {
      val validationError = error.validationErrors.first()
      return errorResult(validationError.message.code, validationError.parameters.toList())
    }
    if (error is ConstraintViolationException) {
      return errorResult(
        Message.REQUEST_VALIDATION_ERROR.code,
        error.constraintViolations.map { "${it.propertyPath}: ${it.message}" },
      )
    }
    if (error is NotFoundException) {
      return errorResult(error.code, (error.resourceId as? Collection<*>)?.toList() ?: listOfNotNull(error.resourceId))
    }
    if (error is ExceptionWithMessage) return errorResult(error.code, error.params)
    if (error is OutOfCreditsException) return errorResult(error.reason.tolgeeMessage.code)
    if (error is ExceptionWithCode) return errorResult(error.code)
    logger.error("MCP tool failed unexpectedly", e)
    return errorResult("unexpected_error_occurred")
  }

  private fun errorResult(
    code: String,
    params: List<Any?>? = null,
  ): CallToolResult {
    val body = mapOf("code" to code, "params" to params).filterValues { it != null && it != emptyList<Any?>() }
    return CallToolResult
      .builder()
      .content(listOf(TextContent(objectMapper.writeValueAsString(body))))
      .isError(true)
      .build()
  }
}

private fun validateArguments(
  tool: McpSchema.Tool,
  arguments: Map<String, Any?>,
) {
  val response = McpJsonDefaults.getSchemaValidator().validate(tool.inputSchema(), arguments)
  if (!response.valid()) throw BadRequestException(Message.REQUEST_VALIDATION_ERROR, listOf(response.errorMessage()))
}

fun Map<String, Any?>.getProjectId(): Long? = getLong("projectId")

fun invalidArgument(
  name: String,
  problem: String,
): Nothing = throw BadRequestException(Message.REQUEST_VALIDATION_ERROR, listOf(name, problem))

private fun missingParam(key: String): Nothing = invalidArgument(key, "required")

fun Map<String, Any?>.renamed(vararg names: Pair<String, String>): Map<String, Any?> =
  names.fold(this) { arguments, (old, new) ->
    if (old !in arguments) return@fold arguments
    arguments - old + (new to (arguments[new] ?: arguments[old]))
  }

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
