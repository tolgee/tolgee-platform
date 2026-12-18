package io.tolgee.hateoas.ee.gitIntegration

import com.fasterxml.jackson.annotation.JsonProperty
import io.swagger.v3.oas.annotations.media.Schema
import io.tolgee.constants.Message
import io.tolgee.model.gitIntegration.GitMergeBlocker
import io.tolgee.model.gitIntegration.GitPullRequestState
import io.tolgee.model.gitIntegration.GitPushMethod
import org.springframework.hateoas.RepresentationModel
import java.io.Serializable

@Suppress("unused")
class GitBranchMappingModel(
  val id: Long,
  @Schema(description = "Name of the Tolgee branch, or null for the project's default branch")
  val tolgeeBranchName: String?,
  @Schema(description = "Id of the Tolgee branch, or null for the project's default branch")
  val tolgeeBranchId: Long?,
  val gitBranch: String,
  val pushMethod: GitPushMethod,
  @Schema(description = "The last commit put on a branch that is committed to")
  val commitSha: String?,
  val commitUrl: String?,
  @Schema(description = "Time of the last successful push")
  val lastPushedAt: Long?,
  val pullRequestNumber: Int?,
  val pullRequestUrl: String?,
  @Schema(description = "How many strings the pull request changes or adds, counted at the last push")
  val pullRequestChanges: Int,
  @Schema(
    description =
      "What is known about the pull request. `PAUSED` means a person committed to its branch. " +
        "Null when there is none, or when a push found nothing left to deliver",
  )
  val pullRequestState: GitPullRequestState?,
  val pullRequestMergedAt: Long?,
  @Schema(
    description =
      "Why an open pull request of an auto-merge branch was not merged at the last look. " +
        "Null when nothing blocks it or nothing is known yet",
  )
  val mergeBlocker: GitMergeBlocker?,
  @Schema(description = "Why the last push failed, or null when it did not")
  val lastError: Message?,
  @Schema(description = "A detail of the failure, for example the path of the file or the provider's message")
  val lastErrorDetail: String?,
  @Schema(description = "When Tolgee pushes this branch by itself, or null when no push is planned")
  val nextPushAt: Long?,
  @Schema(description = "Whether translation data changed since the last push")
  @get:JsonProperty("hasPendingChanges")
  val hasPendingChanges: Boolean,
  @Schema(
    description =
      "Someone changed the translation files in Git and a push would replace that, " +
        "so nothing is pushed until a push is confirmed",
  )
  val changedInGit: Boolean,
) : RepresentationModel<GitBranchMappingModel>(),
  Serializable
