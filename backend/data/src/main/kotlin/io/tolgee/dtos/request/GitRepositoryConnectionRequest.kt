package io.tolgee.dtos.request

import io.swagger.v3.oas.annotations.media.Schema
import io.tolgee.formats.ExportFormat
import io.tolgee.model.gitIntegration.GitPushSchedule
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size

class GitRepositoryConnectionRequest {
  @Schema(
    description =
      "Id of the repository at the Git provider. " +
        "It has to be in the organization's list of available repositories.",
  )
  var repositoryId: Long = 0

  @Schema(description = "The Git branch translations are pushed to.")
  @field:NotBlank
  @field:Size(max = 255)
  var gitBranch: String = ""

  @Schema(
    description =
      "Where the translation files are in the repository. " +
        "Uses the placeholders of the export file structure template, for example `i18n/{languageTag}.json`.",
  )
  @field:NotBlank
  @field:Size(max = 255)
  var fileStructureTemplate: String = ""

  var format: ExportFormat = ExportFormat.JSON

  @Schema(description = "When Tolgee pushes changes by itself.")
  var pushSchedule: GitPushSchedule = GitPushSchedule.QUIET

  var structureDelimiter: Char? = '.'

  @Schema(description = "Message of the commits, also used as the title of the pull request.")
  @field:NotBlank
  @field:Size(max = 200)
  var commitMessage: String = ""
}
