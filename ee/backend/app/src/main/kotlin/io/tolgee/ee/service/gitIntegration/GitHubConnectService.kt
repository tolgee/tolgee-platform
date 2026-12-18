package io.tolgee.ee.service.gitIntegration

import io.tolgee.component.CurrentDateProvider
import io.tolgee.configuration.tolgee.TolgeeProperties
import io.tolgee.constants.Message
import io.tolgee.ee.component.gitIntegration.GitBranchInfo
import io.tolgee.ee.component.gitIntegration.GitHubProvider
import io.tolgee.ee.component.gitIntegration.GitHubRepository
import io.tolgee.ee.component.gitIntegration.GitProviderException
import io.tolgee.ee.component.gitIntegration.GitRepositoryRef
import io.tolgee.exceptions.AuthenticationException
import io.tolgee.exceptions.BadRequestException
import io.tolgee.model.Organization
import io.tolgee.model.gitIntegration.GitAvailableRepository
import io.tolgee.model.gitIntegration.GitProvider
import io.tolgee.repository.gitIntegration.GitAvailableRepositoryRepository
import io.tolgee.security.authentication.AuthenticationFacade
import io.tolgee.security.authentication.JwtService
import io.tolgee.service.project.ProjectService
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.util.UriComponentsBuilder
import java.time.Duration

@Service
class GitHubConnectService(
  private val tolgeeProperties: TolgeeProperties,
  private val jwtService: JwtService,
  private val authenticationFacade: AuthenticationFacade,
  private val gitHubProvider: GitHubProvider,
  private val availableRepositoryRepository: GitAvailableRepositoryRepository,
  private val projectService: ProjectService,
  private val gitPushSchedulingService: GitPushSchedulingService,
  private val currentDateProvider: CurrentDateProvider,
) {
  private val github get() = tolgeeProperties.git.github

  fun authorizeUrl(projectId: Long): String {
    checkConfigured()
    return UriComponentsBuilder
      .fromUriString(AUTHORIZE_URL)
      .queryParam("client_id", github.clientId)
      .queryParam("state", newState(projectId))
      .toUriString()
  }

  fun installUrl(projectId: Long): String {
    checkConfigured()
    return UriComponentsBuilder
      .fromUriString(INSTALL_URL)
      .queryParam("state", newState(projectId))
      .buildAndExpand(github.appSlug)
      .toUriString()
  }

  /**
   * Adds the repositories the current user can push to on GitHub to the list of the project's
   * organization. The user's GitHub token lives only inside this call.
   */
  @Transactional
  fun handleReturn(
    projectId: Long,
    code: String,
    state: String,
  ) {
    checkConfigured()
    checkState(state, projectId)
    val pushable = providerCall { gitHubProvider.listPushableRepositories(gitHubProvider.exchangeCode(code)) }
    val organization = projectService.get(projectId).organizationOwner
    val known =
      availableRepositoryRepository
        .findAllByOrganizationIdAndProvider(organization.id, GitProvider.GITHUB)
        .associateBy { it.repositoryId }
    val knownInstallations = known.values.map { it.installationId }
    val bringsSomethingNew = pushable.any { it.id !in known || it.installationId !in knownInstallations }
    if (bringsSomethingNew) organization.gitInstallationRequestedAt = null
    pushable.forEach { save(known[it.id] ?: newEntry(organization), it) }
    gitPushSchedulingService.onRepositoriesRefreshed(organization.id, pushable)
  }

  /**
   * A member asked an owner on GitHub to approve the app. GitHub tells neither the account nor
   * when it is approved, so the request is only remembered for the organization. It ends when a
   * return from GitHub brings a repository or an installation the organization did not have.
   */
  @Transactional
  fun storeInstallationRequest(projectId: Long) {
    checkConfigured()
    projectService.get(projectId).organizationOwner.gitInstallationRequestedAt = currentDateProvider.date
  }

  @Transactional(readOnly = true)
  fun isWaitingForInstallation(projectId: Long): Boolean {
    checkConfigured()
    val requestedAt = projectService.get(projectId).organizationOwner.gitInstallationRequestedAt ?: return false
    return currentDateProvider.date.time - requestedAt.time < INSTALLATION_REQUEST_VALIDITY.toMillis()
  }

  fun availableRepositories(projectId: Long): List<GitAvailableRepository> {
    checkConfigured()
    val organizationId = projectService.get(projectId).organizationOwner.id
    return availableRepositoryRepository
      .findAllByOrganizationIdAndProvider(organizationId, GitProvider.GITHUB)
      .sortedBy { it.fullName }
  }

  fun getAvailableRepository(
    projectId: Long,
    repositoryId: Long,
  ): GitAvailableRepository {
    checkConfigured()
    val organizationId = projectService.get(projectId).organizationOwner.id
    return availableRepositoryRepository
      .findByOrganizationIdAndProviderAndRepositoryId(organizationId, GitProvider.GITHUB, repositoryId)
      ?: throw BadRequestException(Message.GIT_REPOSITORY_NOT_ALLOWED)
  }

  fun listBranches(
    projectId: Long,
    repositoryId: Long,
  ): List<GitBranchInfo> {
    val repository = getAvailableRepository(projectId, repositoryId)
    return providerCall {
      gitHubProvider.listBranches(GitRepositoryRef(repository.installationId, repository.fullName))
    }.filterNot { GitPushService.isPushBranch(it.name) }
  }

  private fun save(
    entry: GitAvailableRepository,
    repository: GitHubRepository,
  ) {
    entry.repositoryId = repository.id
    entry.installationId = repository.installationId
    entry.fullName = repository.fullName
    entry.defaultBranch = repository.defaultBranch
    availableRepositoryRepository.save(entry)
  }

  private fun newEntry(organization: Organization): GitAvailableRepository {
    return GitAvailableRepository(organization).apply {
      provider = GitProvider.GITHUB
      addedBy = authenticationFacade.authenticatedUserEntity
    }
  }

  private fun newState(projectId: Long): String {
    return jwtService.emitTicket(
      authenticationFacade.authenticatedUser.id,
      JwtService.TicketType.GIT_CONNECT,
      STATE_VALIDITY_MS,
      mapOf(STATE_PROJECT to projectId.toString()),
    )
  }

  private fun checkState(
    state: String,
    projectId: Long,
  ) {
    val ticket =
      try {
        jwtService.validateTicket(state, JwtService.TicketType.GIT_CONNECT)
      } catch (e: AuthenticationException) {
        throw invalidState()
      }
    if (ticket.userAccount.id != authenticationFacade.authenticatedUser.id) throw invalidState()
    if (ticket.data?.get(STATE_PROJECT) != projectId.toString()) throw invalidState()
  }

  private fun invalidState() = BadRequestException(Message.GIT_CONNECT_STATE_INVALID)

  private fun checkConfigured() {
    if (!github.isConfigured()) throw BadRequestException(Message.GIT_PROVIDER_NOT_CONFIGURED)
  }

  private fun <T> providerCall(block: () -> T): T {
    try {
      return block()
    } catch (e: GitProviderException) {
      throw BadRequestException(e.messageCode, listOf(e.detail))
    }
  }

  companion object {
    private const val AUTHORIZE_URL = "https://github.com/login/oauth/authorize"
    private const val INSTALL_URL = "https://github.com/apps/{slug}/installations/new"
    private const val STATE_PROJECT = "projectId"
    private const val STATE_VALIDITY_MS = 10 * 60_000L
    private val INSTALLATION_REQUEST_VALIDITY: Duration = Duration.ofDays(7)
  }
}
