package io.tolgee.dtos.request.key

import io.swagger.v3.oas.annotations.media.Schema
import io.tolgee.dtos.request.KeyInScreenshotPositionDto
import io.tolgee.model.Screenshot
import jakarta.validation.constraints.Size

data class KeyScreenshotDto(
  var text: String? = null,
  @Schema(description = "Ids of screenshot uploaded with /v2/image-upload endpoint")
  var uploadedImageId: Long = 0,
  var positions: List<KeyInScreenshotPositionDto>? = null,
  @field:Size(max = Screenshot.DESCRIPTION_MAX_LENGTH)
  @Schema(
    description =
      "What the screenshot shows, e.g. the page, the component and its state. " +
        "Not shown in the Tolgee UI: it is mainly for agents, so they can tell screenshots apart " +
        "without opening the images. Stored on the screenshot, so every key using the image shares it.",
  )
  var description: String? = null,
)
