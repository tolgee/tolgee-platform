package io.tolgee.hateoas.ee.gitIntegration

import io.swagger.v3.oas.annotations.media.Schema
import io.tolgee.formats.ExportFormat

class GitTranslationFilesModel(
  @Schema(description = "The places that hold translation files, best match first")
  val places: List<GitTranslationFilesPlaceModel>,
  @Schema(description = "The path to start with when no place was found", example = "i18n/en.json")
  val defaultPath: String,
  @Schema(description = "False when the files of the repository could not be listed, so nothing was looked for")
  val listed: Boolean,
)

class GitTranslationFilesPlaceModel(
  @Schema(description = "One file of the place that is in the repository", example = "i18n/en.json")
  val path: String,
  val format: ExportFormat,
  val structureDelimiter: Char?,
  @Schema(description = "How many files a push writes are in the repository already")
  val foundFiles: Int,
  @Schema(description = "How many files the first push creates")
  val newFiles: Int,
  @Schema(description = "Tags of the project languages that have a file there")
  val languages: List<String>,
)
