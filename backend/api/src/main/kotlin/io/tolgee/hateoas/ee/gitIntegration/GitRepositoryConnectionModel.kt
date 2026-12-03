package io.tolgee.hateoas.ee.gitIntegration

import io.swagger.v3.oas.annotations.media.Schema
import io.tolgee.formats.ExportFormat
import io.tolgee.model.gitIntegration.GitProvider
import io.tolgee.model.gitIntegration.GitPushSchedule
import org.springframework.hateoas.RepresentationModel
import org.springframework.hateoas.server.core.Relation
import java.io.Serializable

@Suppress("unused")
@Relation(collectionRelation = "gitRepositoryConnections", itemRelation = "gitRepositoryConnection")
class GitRepositoryConnectionModel(
  val id: Long,
  val provider: GitProvider,
  @Schema(example = "tolgee/tolgee-platform")
  val repositoryFullName: String,
  val format: ExportFormat,
  val structureDelimiter: Char?,
  val fileStructureTemplate: String?,
  val commitMessage: String,
  @Schema(description = "When Tolgee pushes changes by itself")
  val pushSchedule: GitPushSchedule,
  val branches: List<GitBranchMappingModel>,
) : RepresentationModel<GitRepositoryConnectionModel>(),
  Serializable
