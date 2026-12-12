package io.tolgee.mcp.tools

import com.fasterxml.jackson.annotation.JsonIgnore
import com.fasterxml.jackson.annotation.JsonInclude
import com.fasterxml.jackson.annotation.JsonProperty
import com.fasterxml.jackson.annotation.JsonUnwrapped
import com.fasterxml.jackson.annotation.JsonValue
import io.swagger.v3.oas.annotations.media.Schema
import io.tolgee.model.enums.AssignableTranslationState
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.Test
import kotlin.reflect.typeOf

class ToolOutputSchemaTest {
  @Test
  fun `a result class becomes a strict object with the descriptions of its fields`() {
    assertThat(outputSchema(typeOf<SuggestionResult>())).isEqualTo(
      mapOf(
        "type" to "object",
        "properties" to
          mapOf(
            "id" to mapOf("type" to "integer", "description" to "ID of the suggestion"),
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
                    "id" to mapOf("type" to "integer", "description" to "ID of the user"),
                    "name" to mapOf("type" to "string", "description" to "Name of the user"),
                  ),
                "additionalProperties" to false,
                "required" to listOf("id", "name"),
                "description" to "Who made the suggestion",
              ),
            "createdAt" to
              mapOf(
                "type" to listOf("integer", "null"),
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
  fun `a nullable enum may be null and a nullable generic field stays nullable`() {
    val properties = outputSchema(typeOf<WithNullables<Double>>())["properties"] as Map<*, *>

    assertThat(properties["state"]).isEqualTo(
      mapOf(
        "type" to listOf("string", "null"),
        "enum" to listOf("TRANSLATED", "REVIEWED", null),
        "description" to "State",
      ),
    )
    assertThat((properties["value"] as Map<*, *>)["type"]).isEqualTo(listOf("number", "null"))
  }

  @Test
  fun `a class whose JSON could differ from its schema is refused`() {
    mapOf(
      typeOf<WithPropertyOutsideConstructor>() to "outside its constructor",
      typeOf<WithoutDescription>() to "no @Schema description",
      typeOf<Map<String, Any?>>() to "data class",
      typeOf<WithRenamedField>() to "may change its JSON",
      typeOf<WithNullableUnwrapped>() to "cannot be nullable",
      typeOf<WithTheSameFieldTwice>() to "two fields of the same name",
      typeOf<WithEnumOfOtherText>() to "not written to JSON by its constant names",
      typeOf<WithIgnoredGetter>() to "may change its JSON",
      typeOf<WithClassInclusionRule>() to "may change its JSON",
      typeOf<WithEnumOfJsonValue>() to "may change its JSON",
    ).forEach { (type, message) ->
      assertThatThrownBy { outputSchema(type) }.describedAs(type.toString()).hasMessageContaining(message)
    }
  }

  data class WithNullables<T>(
    @Schema(description = "State") val state: AssignableTranslationState?,
    @Schema(description = "Value") val value: T?,
  )

  data class WithPropertyOutsideConstructor(
    @Schema(description = "Declared") val declared: String,
  ) {
    val undeclared = 1
  }

  data class WithoutDescription(
    val field: String,
  )

  data class WithRenamedField(
    @JsonProperty("other") @Schema(description = "Renamed") val field: String,
  )

  data class WithNullableUnwrapped(
    @JsonUnwrapped val key: KeyRef?,
  )

  data class WithTheSameFieldTwice(
    @JsonUnwrapped val key: KeyRef,
    @Schema(description = "Again") val keyName: String,
  )

  data class WithIgnoredGetter(
    @get:JsonIgnore @Schema(description = "Ignored") val field: String,
  )

  @JsonInclude(JsonInclude.Include.NON_NULL)
  data class WithClassInclusionRule(
    @Schema(description = "Maybe") val field: String?,
  )

  enum class JsonValueText {
    A,
    ;

    @JsonValue
    fun json() = "a"
  }

  data class WithEnumOfJsonValue(
    @Schema(description = "Value") val value: JsonValueText,
  )

  enum class OtherText {
    A,
    ;

    override fun toString() = "a"
  }

  data class WithEnumOfOtherText(
    @Schema(description = "Value") val value: OtherText,
  )
}
