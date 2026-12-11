package io.tolgee.mcp.tools

import io.modelcontextprotocol.spec.McpSchema.JsonSchema

class SchemaBuilder(
  private val everyFieldRequired: Boolean = false,
) {
  val properties = mutableMapOf<String, Map<String, Any?>>()
  val requiredFields = mutableListOf<String>()

  fun string(
    name: String,
    description: String,
    required: Boolean = false,
    enum: List<String>? = null,
    nullable: Boolean = false,
  ) {
    properties[name] =
      stringSchema(allowedValues(enum, nullable)) + type("string", nullable) + ("description" to description)
    if (required) requiredFields += name
  }

  private fun allowedValues(
    enum: List<String>?,
    nullable: Boolean,
  ): List<String?>? {
    if (enum == null || !nullable) return enum
    return enum + null
  }

  private fun type(
    jsonType: String,
    nullable: Boolean,
  ): Pair<String, Any> {
    if (nullable) return "type" to listOf(jsonType, "null")
    return "type" to jsonType
  }

  private fun stringSchema(enum: List<String?>?): Map<String, Any?> =
    mapOf("type" to "string", "enum" to enum).filterValues { it != null }

  fun number(
    name: String,
    description: String,
    required: Boolean = false,
    nullable: Boolean = false,
  ) {
    properties[name] = mapOf(type("number", nullable), "description" to description)
    if (required) requiredFields += name
  }

  fun projectId() {
    number(
      "projectId",
      "ID of the project. Can be left out when the credential is bound to one project: " +
        "a project API key, or an OAuth token for one project.",
    )
  }

  fun boolean(
    name: String,
    description: String,
    required: Boolean = false,
  ) {
    properties[name] = mapOf("type" to "boolean", "description" to description)
    if (required) requiredFields += name
  }

  fun stringMap(
    name: String,
    description: String,
    required: Boolean = false,
  ) {
    properties[name] =
      mapOf(
        "type" to "object",
        "description" to description,
        "additionalProperties" to mapOf("type" to "string"),
      )
    if (required) requiredFields += name
  }

  fun objectField(
    name: String,
    description: String,
    required: Boolean = false,
    nullable: Boolean = false,
    fields: (SchemaBuilder.() -> Unit)? = null,
  ) {
    val schema = fields?.let { SchemaBuilder(everyFieldRequired).apply(it).objectSchema() }.orEmpty()
    properties[name] = schema + type("object", nullable) + ("description" to description)
    if (required) requiredFields += name
  }

  fun stringArray(
    name: String,
    description: String,
    required: Boolean = false,
    enum: List<String>? = null,
  ) {
    properties[name] =
      mapOf(
        "type" to "array",
        "description" to description,
        "items" to stringSchema(enum),
      )
    if (required) requiredFields += name
  }

  fun numberArray(
    name: String,
    description: String,
    required: Boolean = false,
  ) {
    properties[name] =
      mapOf(
        "type" to "array",
        "description" to description,
        "items" to mapOf("type" to "number"),
      )
    if (required) requiredFields += name
  }

  fun objectArray(
    name: String,
    description: String,
    required: Boolean = false,
    nullable: Boolean = false,
    items: SchemaBuilder.() -> Unit,
  ) {
    properties[name] = objectArraySchema(items) + type("array", nullable) + ("description" to description)
    if (required) requiredFields += name
  }

  private fun objectArraySchema(items: SchemaBuilder.() -> Unit): Map<String, Any?> =
    mapOf("type" to "array", "items" to SchemaBuilder(everyFieldRequired).apply(items).objectSchema())

  fun objectSchema(): Map<String, Any?> =
    buildMap {
      put("type", "object")
      put("properties", properties)
      put("additionalProperties", false)
      val required = requiredFieldNames()
      if (required.isNotEmpty()) {
        put("required", required)
      }
    }

  private fun requiredFieldNames(): List<String> {
    if (everyFieldRequired) return properties.keys.toList()
    return requiredFields
  }

  fun arrayOfObjectArrays(
    name: String,
    description: String,
    required: Boolean = false,
    items: SchemaBuilder.() -> Unit,
  ) {
    properties[name] =
      mapOf(
        "type" to "array",
        "description" to description,
        "items" to objectArraySchema(items),
      )
    if (required) requiredFields += name
  }

  @Suppress("UNCHECKED_CAST")
  fun build(): JsonSchema =
    JsonSchema(
      "object",
      properties as Map<String, Any?>,
      requiredFields,
      false,
      null,
      null,
    )
}

fun toolSchema(block: SchemaBuilder.() -> Unit): JsonSchema = SchemaBuilder().apply(block).build()

/**
 * A tool's result: every field is always present, a field that may have no value is nullable.
 * The MCP SDK checks each result against it after the tool has run and answers with an error when they differ,
 * so a field added to a result has to be added here too.
 */
fun outputSchema(block: SchemaBuilder.() -> Unit): Map<String, Any?> =
  SchemaBuilder(everyFieldRequired = true).apply(block).objectSchema()

fun pagedOutputSchema(
  itemsDescription: String,
  item: SchemaBuilder.() -> Unit,
): Map<String, Any?> =
  outputSchema {
    objectArray("items", itemsDescription, items = item)
    number("page", "Number of this page, 0-based")
    number("totalPages", "Number of pages")
    number("totalItems", "Number of items on all pages")
  }
