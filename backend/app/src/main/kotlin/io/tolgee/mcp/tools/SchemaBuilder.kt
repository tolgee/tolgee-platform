package io.tolgee.mcp.tools

import io.modelcontextprotocol.spec.McpSchema.JsonSchema

class SchemaBuilder {
  val properties = mutableMapOf<String, Map<String, Any?>>()
  val requiredFields = mutableListOf<String>()

  fun string(
    name: String,
    description: String,
    required: Boolean = false,
    enum: List<String>? = null,
  ) {
    properties[name] = stringSchema(enum) + ("description" to description)
    if (required) requiredFields += name
  }

  private fun stringSchema(enum: List<String>?): Map<String, Any?> =
    mapOf("type" to "string", "enum" to enum).filterValues { it != null }

  fun number(
    name: String,
    description: String,
    required: Boolean = false,
  ) {
    properties[name] = mapOf("type" to "number", "description" to description)
    if (required) requiredFields += name
  }

  fun projectId() {
    number(
      "projectId",
      "ID of the project. Can be left out when the credential is bound to one project: " +
        "a project API key, or an OAuth token for one project.",
    )
  }

  fun organizationId() {
    number(
      "organizationId",
      "ID of the organization, as list_projects returns it in organizationOwnerId",
      required = true,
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
  ) {
    properties[name] = mapOf("type" to "object", "description" to description)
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
    items: SchemaBuilder.() -> Unit,
  ) {
    properties[name] = objectArraySchema(items) + ("description" to description)
    if (required) requiredFields += name
  }

  private fun objectArraySchema(items: SchemaBuilder.() -> Unit): Map<String, Any?> {
    val nested = SchemaBuilder().apply(items)
    val itemSchema =
      buildMap<String, Any?> {
        put("type", "object")
        put("properties", nested.properties)
        put("additionalProperties", false)
        if (nested.requiredFields.isNotEmpty()) {
          put("required", nested.requiredFields)
        }
      }
    return mapOf("type" to "array", "items" to itemSchema)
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
