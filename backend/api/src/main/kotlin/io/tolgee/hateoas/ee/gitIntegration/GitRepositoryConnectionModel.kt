package io.tolgee.hateoas.ee.gitIntegration

import io.swagger.v3.oas.annotations.media.Schema
import io.tolgee.formats.ExportFormat
import io.tolgee.model.enums.TranslationState
import io.tolgee.model.gitIntegration.GitProvider
import io.tolgee.model.gitIntegration.GitPushKeys
import io.tolgee.model.gitIntegration.GitPushSchedule
import org.springframework.hateoas.RepresentationModel
import org.springframework.hateoas.server.core.Relation
import java.io.Serializable

@Suppress("unused")
@Relation(collectionRelation = "gitRepositoryConnections", itemRelation = "gitRepositoryConnection")
class GitRepositoryConnectionModel(
  val id: Long,
  val provider: GitProvider,
  @Schema(description = "The access token the repository is reached with. Null for a provider that uses none.")
  val accessToken: GitAccessTokenModel?,
  @Schema(description = "Id of the repository at the Git provider")
  val repositoryId: Long,
  @Schema(example = "tolgee/tolgee-platform")
  val repositoryFullName: String,
  val format: ExportFormat,
  val structureDelimiter: Char?,
  val fileStructureTemplate: String?,
  @Schema(
    description =
      "The translation files as a person would enter them: the file of the base language when " +
        "it stands for the stored pattern, otherwise the pattern.",
    example = "i18n/en.json",
  )
  val path: String,
  @Schema(description = "Tags of the languages that are pushed. All languages of the project when null.")
  val languages: Set<String>?,
  val filterState: List<TranslationState>,
  val filterTagIn: List<String>,
  val filterTagNotIn: List<String>,
  val pushKeys: GitPushKeys,
  val commitMessage: String,
  @Schema(description = "When Tolgee pushes changes by itself")
  val pushSchedule: GitPushSchedule,
  val branches: List<GitBranchMappingModel>,
) : RepresentationModel<GitRepositoryConnectionModel>(),
  Serializable
