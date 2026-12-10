package io.tolgee.development.testDataBuilder.builders

import io.tolgee.development.testDataBuilder.EntityDataBuilder
import io.tolgee.model.gitIntegration.GitAccessToken

class GitAccessTokenBuilder(
  val projectBuilder: ProjectBuilder,
) : EntityDataBuilder<GitAccessToken, GitAccessTokenBuilder> {
  override var self: GitAccessToken = GitAccessToken(projectBuilder.self)
}
