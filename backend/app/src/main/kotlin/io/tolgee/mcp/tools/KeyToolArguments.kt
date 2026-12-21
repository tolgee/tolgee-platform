package io.tolgee.mcp.tools

import io.tolgee.api.v2.controllers.keys.KeyFacade
import io.tolgee.dtos.RelatedKeyDto
import io.tolgee.dtos.request.KeyInScreenshotPositionDto
import io.tolgee.dtos.request.key.KeyScreenshotDto
import io.tolgee.model.Screenshot
import io.tolgee.model.key.Key
import io.tolgee.model.key.KeyUsageContextItem

fun KeyFacade.get(arguments: Map<String, Any?>): Key =
  get(arguments.requireString("keyName"), arguments.getString("namespace"), arguments.getString("branch"))

fun SchemaBuilder.screenshotsField(
  description: String,
  required: Boolean = false,
) {
  objectArray("screenshots", description, required) {
    number(
      "uploadedImageId",
      "Image ID from get_image_upload_url (recommended) or upload_image. Usable in one call only: " +
        "to put one image on several keys, name it under each of them in the same call.",
      required = true,
    )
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
