package io.tolgee.hateoas.ee.gitIntegration

import io.swagger.v3.oas.annotations.media.Schema
import org.springframework.hateoas.RepresentationModel
import java.io.Serializable

@Suppress("unused")
class GitPushPreviewModel(
  @Schema(
    description =
      "The files a push would change right now, compared with the open pull request when there is one, " +
        "otherwise with the target branch",
  )
  val files: List<GitPreviewFileModel>,
) : RepresentationModel<GitPushPreviewModel>(),
  Serializable

@Suppress("unused")
class GitPreviewFileModel(
  val path: String,
  @Schema(description = "The file as it is now, null when it is not there yet or when the file is too large")
  val before: String?,
  @Schema(description = "The file after the push, null when the file is too large")
  val after: String?,
  @Schema(description = "True when the content is left out because of its size")
  val tooLarge: Boolean,
  val changedKeys: Int,
  val addedKeys: Int,
) : Serializable
