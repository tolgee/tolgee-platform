package io.tolgee.dtos.request.translation

import io.swagger.v3.oas.annotations.media.Schema
import io.tolgee.dtos.request.key.KeyScreenshotDto
import io.tolgee.model.key.KeyUsageContextItem
import jakarta.validation.Valid
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.NotNull
import jakarta.validation.constraints.Size
import org.hibernate.validator.constraints.Length

class ImportKeysItemDto(
  /**
   * Key full path is stored as name in entity
   */
  @Schema(description = "Key name to set translations for", example = "what_a_key_to_translate")
  @field:NotBlank
  @field:Length(max = 2000)
  val name: String = "",
  @field:Length(max = 100)
  @Schema(description = "The namespace of the key. (When empty or null default namespace will be used)")
  val namespace: String? = null,
  @Schema(
    description = "Description of key",
    example = "This key is used on homepage. It's a label of sign up button.",
  )
  val description: String?,
  /**
   * Map of language tag -> text
   */
  @field:NotNull
  @Schema(
    description = "Object mapping language tag to translation",
    example = "{\"en\": \"What a translated value!\", \"cs\": \"Jaká to přeložená hodnota!\"}",
  )
  val translations: Map<String, String?> = mapOf(),
  @Schema(
    description = "Tags of the key",
    example = "[\"homepage\", \"user-profile\"]",
  )
  val tags: List<String>? = null,
  @Schema(
    description = "Arbitrary structured metadata (custom values) stored on the key",
    example = "{\"reactComponent\": \"SignUpButton\"}",
  )
  val custom: Map<String, Any?>? = null,
  @Schema(
    description = "Comments to attach to the key",
    example = "[\"Shown in the homepage hero section\"]",
  )
  val comments: List<String>? = null,
  @field:Valid
  @Schema(description = "Code references: where the key is used in the source code")
  val codeReferences: List<KeyCodeReferenceRequest>? = null,
  @Schema(
    description =
      "Screenshots to attach to the key, referencing images uploaded with the /v2/image-upload endpoint. " +
        "Unlike the other fields, screenshots are attached even when the key already exists.",
  )
  val screenshots: List<KeyScreenshotDto>? = null,
  @field:Valid
  @field:Size(max = KeyUsageContextItem.MAX_ITEMS)
  @Schema(description = KeyUsageContextItem.SCHEMA_DESCRIPTION)
  val usageContext: List<KeyUsageContextItem>? = null,
)
