package io.tolgee.model.key

import io.swagger.v3.oas.annotations.media.Schema
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size
import java.io.Serializable

data class KeyUsageContextItem(
  @field:NotBlank
  @field:Size(max = COMPONENT_MAX_LEN)
  @Schema(
    description = "Name of the UI component (or other place in the app) using the key",
    example = "CheckoutSummary",
  )
  var component: String = "",
  @field:Size(max = DESCRIPTION_MAX_LEN)
  @Schema(
    description = "What this text is for in that component, in terms a translator who cannot read the code understands",
    example = "Label of the order total on the last checkout step. Space is tight.",
  )
  var description: String = "",
) : Serializable {
  companion object {
    const val COMPONENT_MAX_LEN = 300
    const val DESCRIPTION_MAX_LEN = 500
    const val MAX_ITEMS = 10
    const val SCHEMA_DESCRIPTION =
      "Where the key is used: the UI components showing it and what the text is for in each. " +
        "It's used as a context for Tolgee AI translator."
  }
}
