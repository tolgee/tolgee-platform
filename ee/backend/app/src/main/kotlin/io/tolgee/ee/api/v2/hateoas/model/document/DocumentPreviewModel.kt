package io.tolgee.ee.api.v2.hateoas.model.document

import io.swagger.v3.oas.annotations.media.Schema

@Schema(description = "Rendered pages of a translated document. Coordinates are PDF points from the page's top left.")
class DocumentPreviewModel(
  val pages: List<PreviewPageModel>,
  @Schema(description = "Where each segment's text was found in the rendered pages; segments not found are missing")
  val segments: List<SegmentBoxModel>,
)

class PreviewPageModel(
  val index: Int,
  val width: Float,
  val height: Float,
  @Schema(description = "API path of the page PNG, it needs the same authentication as other API calls")
  val imageUrl: String,
)

class SegmentBoxModel(
  val keyId: Long,
  val page: Int,
  val x: Float,
  val y: Float,
  val w: Float,
  val h: Float,
)
