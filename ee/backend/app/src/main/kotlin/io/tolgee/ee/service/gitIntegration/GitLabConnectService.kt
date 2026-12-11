package io.tolgee.ee.service.gitIntegration

import com.github.benmanes.caffeine.cache.Caffeine
import io.tolgee.component.CurrentDateProvider
import io.tolgee.constants.Message
import io.tolgee.ee.component.gitIntegration.GitBranchInfo
import io.tolgee.ee.component.gitIntegration.GitLabDirectoryInterface
import io.tolgee.ee.component.gitIntegration.GitLabRepository
import io.tolgee.ee.component.gitIntegration.GitProviderException
import io.tolgee.ee.component.gitIntegration.GitRepositoryRef
import io.tolgee.ee.component.gitIntegration.GitTokenAccess
import io.tolgee.exceptions.BadRequestException
import io.tolgee.exceptions.NotFoundException
import io.tolgee.model.Project
import io.tolgee.model.gitIntegration.GitAccessToken
import io.tolgee.model.gitIntegration.GitProvider
import io.tolgee.repository.gitIntegration.GitAccessTokenRepository
import jakarta.persistence.EntityManager
import org.springframework.stereotype.Service
import java.net.URI
import java.time.Duration
import java.util.Date
import java.util.concurrent.TimeUnit

/** A GitLab project a stored access token of the Tolgee project can push to. */
class GitLabAvailableRepository(
  val token: GitAccessToken,
  val repository: GitLabRepository,
)

@Service
class GitLabConnectService(
  private val gitLab: GitLabDirectoryInterface,
  private val accessTokenRepository: GitAccessTokenRepository,
  private val entityManager: EntityManager,
  private val currentDateProvider: CurrentDateProvider,
  private val schedulingService: GitPushSchedulingService,
) {
  /** Typing a path asks for the repository again and again, and GitLab is asked for the whole list each time. */
  private val repositoryLists =
    Caffeine
      .newBuilder()
      .maximumSize(MAX_KEPT_LISTS)
      .expireAfterWrite(KEPT_SECONDS, TimeUnit.SECONDS)
      .build<Long, List<GitLabRepository>>()

  /** Stores a token GitLab accepts. [url] is null for GitLab.com. */
  fun addToken(
    projectId: Long,
    url: String?,
    token: String,
  ): GitAccessToken {
    val access = GitTokenAccess(baseUrlOf(url), token.trim())
    val info = providerCall { gitLab.readToken(access) }
    removeForgotten(projectId)
    val entity =
      GitAccessToken(entityManager.getReference(Project::class.java, projectId)).apply {
        provider = GitProvider.GITLAB
        baseUrl = access.baseUrl
        this.token = access.token
        name = info.name
        expiresAt = info.expiresAt
      }
    return accessTokenRepository.save(entity)
  }

  /**
   * Replaces the token for every repository connected with it. The new one is checked at the same
   * GitLab, and the failing branches of those repositories are tried again right away.
   */
  fun changeToken(
    projectId: Long,
    accessTokenId: Long,
    token: String,
  ): GitAccessToken {
    val entity = accessTokenRepository.findByProjectIdAndId(projectId, accessTokenId) ?: throw NotFoundException()
    val access = GitTokenAccess(entity.baseUrl, token.trim())
    val info = providerCall { gitLab.readToken(access) }
    entity.token = access.token
    entity.name = info.name
    entity.expiresAt = info.expiresAt
    accessTokenRepository.save(entity)
    repositoryLists.invalidate(entity.id)
    schedulingService.onAccessTokenChanged(entity.id)
    return entity
  }

  /**
   * What the stored tokens can push to. A token GitLab does not accept any more offers nothing,
   * and does not hide what the other tokens offer.
   */
  fun availableRepositories(projectId: Long): List<GitLabAvailableRepository> {
    removeForgotten(projectId)
    return tokens(projectId)
      .flatMap { token ->
        val repositories = runCatching { repositoriesOf(token) }.getOrDefault(emptyList())
        repositories.map { GitLabAvailableRepository(token, it) }
      }.distinctBy { it.repository.fullName to it.token.baseUrl }
      .sortedBy { it.repository.fullName }
  }

  fun getAvailableRepository(
    projectId: Long,
    accessTokenId: Long?,
    repositoryId: Long,
  ): GitLabAvailableRepository {
    val token =
      accessTokenId?.let { accessTokenRepository.findByProjectIdAndId(projectId, it) }
        ?: throw BadRequestException(Message.GIT_REPOSITORY_NOT_ALLOWED)
    // The list is cut for a token that reaches very many projects, so one that is not in it is asked for alone.
    val repository =
      providerCall {
        repositoriesOf(token).find { it.id == repositoryId }
          ?: gitLab.findPushableRepository(accessOf(token), repositoryId)
      } ?: throw BadRequestException(Message.GIT_REPOSITORY_NOT_ALLOWED)
    return GitLabAvailableRepository(token, repository)
  }

  fun listBranches(repo: GitRepositoryRef): List<GitBranchInfo> = providerCall { gitLab.listBranches(repo) }

  /** A token goes with the last repository that uses it. */
  fun removeIfUnused(token: GitAccessToken) {
    accessTokenRepository.deleteIfUnused(token.id)
  }

  private fun removeForgotten(projectId: Long) {
    val dayAgo = Date(currentDateProvider.date.time - UNUSED_TOKEN_KEPT.toMillis())
    accessTokenRepository.deleteUnusedCreatedBefore(projectId, dayAgo)
  }

  private fun tokens(projectId: Long): List<GitAccessToken> {
    return accessTokenRepository.findAllByProjectIdAndProviderOrderByIdDesc(projectId, GitProvider.GITLAB)
  }

  private fun repositoriesOf(token: GitAccessToken): List<GitLabRepository> {
    return repositoryLists.get(token.id) { gitLab.listPushableRepositories(accessOf(token)) }
  }

  private fun baseUrlOf(url: String?): String {
    if (url.isNullOrBlank()) return GITLAB_COM
    val uri = runCatching { URI(url.trim().trimEnd('/')) }.getOrNull() ?: throw invalidUrl()
    val isPlainAddress = uri.userInfo == null && uri.rawQuery == null && uri.rawFragment == null
    if (uri.scheme != "https" || uri.host.isNullOrBlank() || !isPlainAddress) throw invalidUrl()
    return uri.toString()
  }

  private fun invalidUrl() = BadRequestException(Message.URL_NOT_VALID)

  private fun <T> providerCall(block: () -> T): T {
    try {
      return block()
    } catch (e: GitProviderException) {
      throw BadRequestException(e.messageCode, listOf(e.detail))
    }
  }

  companion object {
    const val GITLAB_COM = "https://gitlab.com"
    private const val MAX_KEPT_LISTS = 200L
    private const val KEPT_SECONDS = 60L
    private val UNUSED_TOKEN_KEPT: Duration = Duration.ofDays(1)

    fun accessOf(token: GitAccessToken) = GitTokenAccess(token.baseUrl, token.token)

    fun repoOf(
      token: GitAccessToken,
      repository: GitLabRepository,
    ) = GitRepositoryRef(0, repository.fullName, GitProvider.GITLAB, accessOf(token), repository.id)
  }
}
