package io.tolgee.ee.component.gitIntegration

import io.tolgee.constants.Message
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.context.annotation.Primary

/** Replaces GitHub and GitLab with a provider in memory, for the E2E backend. */
@Configuration
@ConditionalOnProperty(name = ["tolgee.internal.fake-git-provider"], havingValue = "true")
class FakeGitProviderConfiguration {
  @Bean
  fun fakeGitProvider(): InMemoryGitProvider = InMemoryGitProvider { FILES_OF_REPOSITORY[it] ?: INITIAL_FILES }

  @Bean
  @Primary
  fun fakeGitLabDirectory(): GitLabDirectoryInterface = FakeGitLabDirectory()

  companion object {
    /** A repository that has no translation files yet. */
    const val REPOSITORY_WITHOUT_TRANSLATIONS = "tolgee/web"

    val INITIAL_FILES =
      mapOf(
        "i18n/en.json" to """{"hello":"Hi","cart":{"items":"Items"}}""",
        "i18n/cs.json" to """{"hello":"Ahoj","cart":{"items":"Položky"}}""",
      )
    private val FILES_OF_REPOSITORY = mapOf(REPOSITORY_WITHOUT_TRANSLATIONS to mapOf("README.md" to "# Web"))
  }
}

/** Stands in for GitLab while a repository is connected: every access token is accepted but one. */
class FakeGitLabDirectory : GitLabDirectoryInterface {
  override fun readToken(access: GitTokenAccess): GitLabTokenInfo {
    if (access.token == REJECTED_TOKEN) throw GitProviderException(Message.GIT_ACCESS_TOKEN_REJECTED, null)
    return GitLabTokenInfo("tolgee-bot", null)
  }

  override fun listPushableRepositories(access: GitTokenAccess) = listOf(GitLabRepository(501, REPOSITORY, "main"))

  override fun findPushableRepository(
    access: GitTokenAccess,
    repositoryId: Long,
  ) = listPushableRepositories(access).find { it.id == repositoryId }

  override fun listBranches(repo: GitRepositoryRef) =
    listOf(GitBranchInfo("main", false), GitBranchInfo("develop", false))

  companion object {
    const val REJECTED_TOKEN = "rejected"
    const val REPOSITORY = "tolgee/gitlab-app"
  }
}
