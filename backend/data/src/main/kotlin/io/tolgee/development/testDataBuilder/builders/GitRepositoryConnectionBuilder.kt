package io.tolgee.development.testDataBuilder.builders

import io.tolgee.development.testDataBuilder.FT
import io.tolgee.model.gitIntegration.GitBranchMapping
import io.tolgee.model.gitIntegration.GitRepositoryConnection

class GitRepositoryConnectionBuilder(
  val projectBuilder: ProjectBuilder,
) : BaseEntityDataBuilder<GitRepositoryConnection, GitRepositoryConnectionBuilder>() {
  override var self: GitRepositoryConnection = GitRepositoryConnection(projectBuilder.self)

  val branches = mutableListOf<GitBranchMappingBuilder>()

  fun addBranch(ft: FT<GitBranchMapping>) = addOperation(branches, ft)
}
