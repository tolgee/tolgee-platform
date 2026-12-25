package io.tolgee.dtos.request

import io.swagger.v3.oas.annotations.media.Schema
import io.tolgee.formats.ExportFormat
import io.tolgee.model.enums.TranslationState
import io.tolgee.model.gitIntegration.GitProvider
import io.tolgee.model.gitIntegration.GitPushKeys
import io.tolgee.model.gitIntegration.GitPushMethod
import io.tolgee.model.gitIntegration.GitPushSchedule
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size

/** What can be set when a repository is connected and changed later. */
open class GitRepositoryConnectionSettingsRequest {
  @Schema(
    description =
      "Where the translation files are in the repository: the file of one language (`i18n/en.json`), " +
        "a folder (`i18n/`), or a path with the placeholders of the export file structure template " +
        "(`i18n/{namespace}/{languageTag}.json`).",
  )
  @field:NotBlank
  @field:Size(max = 255)
  var path: String = ""

  var format: ExportFormat = ExportFormat.JSON

  @Schema(description = "When Tolgee pushes changes by itself.")
  var pushSchedule: GitPushSchedule = GitPushSchedule.QUIET

  var structureDelimiter: Char? = '.'

  @Schema(description = "Message of the commits, also used as the title of the pull request.")
  @field:NotBlank
  @field:Size(max = 200)
  var commitMessage: String = ""

  @Schema(description = "Tags of the languages to push. All languages of the project when null or empty.")
  var languages: Set<String>? = null

  @Schema(description = "States of the translations to push. `TRANSLATED` and `REVIEWED` when null.")
  @field:Size(min = 1)
  var filterState: List<TranslationState>? = null

  @Schema(description = "Push only keys with one of these tags. `*` matches any characters.")
  var filterTagIn: List<String>? = null

  @Schema(description = "Leave out keys with one of these tags. `*` matches any characters.")
  var filterTagNotIn: List<String>? = null

  @Schema(
    description =
      "`EXISTING` pushes only keys that are in the base language file of the repository. " +
        "Nothing is pushed while the repository has no such file.",
  )
  var pushKeys: GitPushKeys = GitPushKeys.ALL
}

class GitRepositoryConnectionRequest : GitRepositoryConnectionSettingsRequest() {
  var provider: GitProvider = GitProvider.GITHUB

  @Schema(description = "The access token that reaches the repository. Only for providers that use one.")
  var accessTokenId: Long? = null

  @Schema(
    description =
      "Id of the repository at the Git provider. " +
        "On GitHub it has to be in the organization's list of available repositories.",
  )
  var repositoryId: Long = 0

  @Schema(description = "The Git branch translations are pushed to.")
  @field:NotBlank
  @field:Size(max = 255)
  var gitBranch: String = ""

  @Schema(description = "How the branch is pushed. With `COMMIT` the first push waits for a person.")
  var pushMethod: GitPushMethod = GitPushMethod.PULL_REQUEST
}
