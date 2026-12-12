package io.tolgee.mcp.tools

import io.modelcontextprotocol.json.McpJsonDefaults
import io.swagger.v3.oas.annotations.media.Schema
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.Test
import tools.jackson.module.kotlin.jacksonObjectMapper
import kotlin.reflect.typeOf

class ToolOutputSchemaTest {
  @Test
  fun `a result class becomes a strict object with the descriptions of its fields`() {
    assertThat(outputSchema(typeOf<SuggestionResult>())).isEqualTo(
      mapOf(
        "type" to "object",
        "properties" to
          mapOf(
            "id" to mapOf("type" to "number", "description" to "ID of the suggestion"),
            "translation" to
              mapOf("type" to listOf("string", "null"), "description" to "The suggested translation text"),
            "state" to
              mapOf(
                "type" to "string",
                "enum" to listOf("ACTIVE", "ACCEPTED", "DECLINED"),
                "description" to "State of the suggestion",
              ),
            "isPlural" to mapOf("type" to "boolean", "description" to "Whether the suggestion is a plural"),
            "author" to
              mapOf(
                "type" to listOf("object", "null"),
                "properties" to
                  mapOf(
                    "id" to mapOf("type" to "number", "description" to "ID of the user"),
                    "name" to mapOf("type" to "string", "description" to "Name of the user"),
                  ),
                "additionalProperties" to false,
                "required" to listOf("id", "name"),
                "description" to "Who made the suggestion",
              ),
            "createdAt" to
              mapOf(
                "type" to listOf("number", "null"),
                "description" to "When the suggestion was made, in milliseconds since the Unix epoch",
              ),
          ),
        "additionalProperties" to false,
        "required" to listOf("id", "translation", "state", "isPlural", "author", "createdAt"),
      ),
    )
  }

  @Test
  fun `a page describes its items and an unwrapped group is part of the item itself`() {
    val schema = outputSchema(typeOf<Paged<ListedKey>>())

    assertThat(schema["required"]).isEqualTo(listOf("items", "page", "totalPages", "totalItems"))
    val items = (schema["properties"] as Map<*, *>)["items"] as Map<*, *>
    assertThat(items["type"]).isEqualTo("array")
    val item = items["items"] as Map<*, *>
    assertThat(item["required"]).isEqualTo(listOf("keyId", "keyName", "namespace", "tags"))
    assertThat((item["properties"] as Map<*, *>)["tags"])
      .isEqualTo(mapOf("type" to "array", "items" to mapOf("type" to "string"), "description" to "Tags of the key"))
  }

  @Test
  fun `free-form metadata is an object of any shape and a list of objects may be null`() {
    val properties = outputSchema(typeOf<KeyDetail>())["properties"] as Map<*, *>

    assertThat((properties["custom"] as Map<*, *>).keys).containsExactlyInAnyOrder("type", "description")
    assertThat((properties["custom"] as Map<*, *>)["type"]).isEqualTo(listOf("object", "null"))
    assertThat((properties["usageContext"] as Map<*, *>)["type"]).isEqualTo(listOf("array", "null"))
  }

  @Test
  fun `what is serialized for a result is what its schema allows, nulls included`() {
    val result =
      KeyDetail(KeyIdentity(1, "a", null), null, null, emptyList(), null, false, null, null)

    val json = jacksonObjectMapper().writeValueAsString(result)

    assertThat(json).startsWith("""{"keyId":1,"keyName":"a","namespace":null,"description":null,""")
    val validation =
      McpJsonDefaults
        .getSchemaValidator()
        .validate(outputSchema(typeOf<KeyDetail>()), jacksonObjectMapper().readValue(json, Map::class.java))
    assertThat(validation.valid()).describedAs(validation.errorMessage()).isTrue()
  }

  @Test
  fun `a class that would return more than its schema says is refused`() {
    assertThatThrownBy { outputSchema(typeOf<WithPropertyOutsideConstructor>()) }
      .hasMessageContaining("outside its constructor")
    assertThatThrownBy { outputSchema(typeOf<WithoutDescription>()) }.hasMessageContaining("no @Schema description")
    assertThatThrownBy { outputSchema(typeOf<Map<String, Any?>>()) }.hasMessageContaining("data class")
  }

  data class WithPropertyOutsideConstructor(
    @Schema(description = "Declared") val declared: String,
  ) {
    val undeclared = 1
  }

  data class WithoutDescription(
    val field: String,
  )
}
