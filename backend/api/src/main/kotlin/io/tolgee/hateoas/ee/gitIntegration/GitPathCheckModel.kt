package io.tolgee.hateoas.ee.gitIntegration

import io.swagger.v3.oas.annotations.media.Schema
import io.tolgee.formats.ExportFormat

class GitPathCheckModel(
  val status: Status,
  @Schema(description = "How many files a push writes are in the repository already")
  val foundFiles: Int,
  @Schema(description = "How many files the first push creates")
  val newFiles: Int,
  @Schema(description = "Name of a found file, or of a file the first push creates", example = "en.json")
  val exampleFileName: String?,
  @Schema(description = "Name of a file there that a push does not write", example = "en-US.json")
  val otherFileName: String?,
  @Schema(description = "The format the found files seem to be in")
  val format: ExportFormat?,
  val structureDelimiter: Char?,
) {
  enum class Status {
    FOUND,
    NEW,
    OTHER_NAMES,
    EMPTY,
    NO_LANGUAGE,
    AMBIGUOUS,
    NEEDS_NAMESPACE,
    WRONG_EXTENSION,
    INVALID,
    CANNOT_LIST,
  }
}
