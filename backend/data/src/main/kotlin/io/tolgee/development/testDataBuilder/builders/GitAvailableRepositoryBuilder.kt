package io.tolgee.development.testDataBuilder.builders

import io.tolgee.development.testDataBuilder.EntityDataBuilder
import io.tolgee.model.gitIntegration.GitAvailableRepository

class GitAvailableRepositoryBuilder(
  val organizationBuilder: OrganizationBuilder,
) : EntityDataBuilder<GitAvailableRepository, GitAvailableRepositoryBuilder> {
  override var self: GitAvailableRepository = GitAvailableRepository(organizationBuilder.self)
}
