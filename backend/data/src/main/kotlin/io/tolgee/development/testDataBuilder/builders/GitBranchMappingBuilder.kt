package io.tolgee.development.testDataBuilder.builders

import io.tolgee.development.testDataBuilder.EntityDataBuilder
import io.tolgee.model.gitIntegration.GitBranchMapping

class GitBranchMappingBuilder(
  val connectionBuilder: GitRepositoryConnectionBuilder,
) : EntityDataBuilder<GitBranchMapping, GitBranchMappingBuilder> {
  override var self: GitBranchMapping = GitBranchMapping(connectionBuilder.self)
}
