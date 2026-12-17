package io.tolgee.ee.service.gitIntegration

import io.tolgee.component.CurrentDateProvider
import io.tolgee.constants.Message
import io.tolgee.ee.component.gitIntegration.GitHubRepository
import io.tolgee.ee.component.gitIntegration.GitPushTiming
import io.tolgee.model.gitIntegration.GitBranchMapping
import io.tolgee.model.gitIntegration.GitProvider
import io.tolgee.model.gitIntegration.GitPushSchedule
import io.tolgee.model.gitIntegration.GitRepositoryConnection
import io.tolgee.repository.gitIntegration.GitBranchMappingRepository
import io.tolgee.repository.gitIntegration.GitDueBranch
import io.tolgee.repository.gitIntegration.GitRepositoryConnectionRepository
import io.tolgee.service.branching.BranchService
import jakarta.persistence.EntityManager
import jakarta.persistence.LockModeType
import org.springframework.data.domain.PageRequest
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Duration
import java.util.Date

@Service
class GitPushSchedulingService(
  private val branchMappingRepository: GitBranchMappingRepository,
  private val connectionRepository: GitRepositoryConnectionRepository,
  private val currentDateProvider: CurrentDateProvider,
  private val entityManager: EntityManager,
  private val branchService: BranchService,
) {
  /**
   * Translation data changed in the Tolgee branches with [branchIds], or in every branch when it
   * is null. A null id stands for the default branch, which a change in a project without
   * branching names that way.
   */
  @Transactional
  fun markChanged(
    projectId: Long,
    branchIds: Set<Long?>? = null,
  ) {
    val rows = branchMappingRepository.findAllLockedByProjectId(projectId)
    if (branchIds == null) return rows.forEach { stamp(it) }
    val isDefaultChanged = null in branchIds || branchService.getDefaultBranch(projectId)?.id in branchIds
    rows
      .filter { row -> row.branch?.let { it.id in branchIds } ?: isDefaultChanged }
      .forEach { stamp(it) }
  }

  /** Changed settings wait for the next push the way a change in Tolgee does. */
  @Transactional
  fun markSettingsChanged(connection: GitRepositoryConnection) {
    mark(connection.branches)
  }

  /**
   * After a new rhythm: changes that wait are pushed when the new rhythm says. The first push that
   * connecting plans does not come by itself once the rhythm is manual, and comes at once when the
   * rhythm stops being manual.
   */
  @Transactional
  fun planAgain(
    connection: GitRepositoryConnection,
    leavesManual: Boolean,
  ) {
    connection.branches.forEach { mapping ->
      lockFresh(mapping)
      if (mapping.pendingSince != null) planWaiting(mapping)
      if (connection.pushSchedule == GitPushSchedule.MANUAL) mapping.nextPushAt = null
      if (leavesManual && missesFirstPush(mapping)) mapping.nextPushAt = currentDateProvider.date
      branchMappingRepository.save(mapping)
    }
  }

  private fun missesFirstPush(mapping: GitBranchMapping): Boolean {
    val isNew = mapping.lastPushedAt == null && mapping.pullRequestState == null && !mapping.changedInGit
    return isNew && mapping.nextPushAt == null
  }

  private fun mark(mappings: Collection<GitBranchMapping>) {
    mappings.forEach { mapping ->
      lockFresh(mapping)
      stamp(mapping)
    }
  }

  /** The caller holds the row's lock. */
  private fun stamp(mapping: GitBranchMapping) {
    mapping.lastChangeAt = currentDateProvider.date
    planWaiting(mapping)
    branchMappingRepository.save(mapping)
  }

  fun findDueIds(limit: Int): List<Long> {
    if (limit < 1) return emptyList()
    return branchMappingRepository.findDueIds(currentDateProvider.date, PageRequest.ofSize(limit))
  }

  /** A branch that is due, or null when it is not due or no longer connected. */
  fun findDue(branchMappingId: Long): GitDueBranch? {
    return branchMappingRepository.findDue(branchMappingId, currentDateProvider.date)
  }

  /** The checker could not push now, for a reason that has nothing to do with the repository. */
  @Transactional
  fun postpone(branchMappingId: Long) {
    val mapping = findLocked(branchMappingId) ?: return
    mapping.nextPushAt = Date(currentDateProvider.date.time + POSTPONE.toMillis())
    branchMappingRepository.save(mapping)
  }

  fun findDueCheckIds(limit: Int): List<Long> {
    if (limit < 1) return emptyList()
    return branchMappingRepository.findDueCheckIds(currentDateProvider.date, PageRequest.ofSize(limit))
  }

  fun findDueCheck(branchMappingId: Long): GitDueBranch? {
    return branchMappingRepository.findDueCheck(branchMappingId, currentDateProvider.date)
  }

  @Transactional
  fun postponeCheck(branchMappingId: Long) {
    val mapping = findLocked(branchMappingId) ?: return
    mapping.nextCheckAt = Date(currentDateProvider.date.time + POSTPONE.toMillis())
    branchMappingRepository.save(mapping)
  }

  /** The caller holds the row's lock. */
  fun planWaiting(mapping: GitBranchMapping) {
    val now = currentDateProvider.date
    mapping.pendingSince = mapping.pendingSince ?: now
    mapping.nextPushAt =
      GitPushTiming.nextPushAt(
        now = now,
        schedule = mapping.connection.pushSchedule,
        pendingSince = mapping.pendingSince,
        lastPushedAt = mapping.lastPushedAt,
        lastFailedAt = mapping.lastFailedAt,
        failedAttempts = mapping.failedAttempts,
      )
  }

  /**
   * A commit lands with no review. So a row that starts to commit is not pushed at once like a
   * new pull request: it waits the quiet time, counted from now. The caller holds the row's lock.
   */
  fun planFirstCommit(mapping: GitBranchMapping) {
    mapping.pendingSince = currentDateProvider.date
    planWaiting(mapping)
  }

  /**
   * After a return from GitHub. A reinstalled app has a new installation id and a repository may
   * have been renamed, so the organization's connections take both from the fresh list, and their
   * failing branches are tried again right away.
   */
  @Transactional
  fun onRepositoriesRefreshed(
    organizationId: Long,
    repositories: List<GitHubRepository>,
  ) {
    if (repositories.isEmpty()) return
    val byId = repositories.associateBy { it.id }
    val now = currentDateProvider.date
    val connections =
      connectionRepository.findAllByOrganizationIdAndRepositoryIdIn(organizationId, GitProvider.GITHUB, byId.keys)
    connections.forEach { connection ->
      val repository = byId.getValue(connection.repositoryId)
      connection.installationId = repository.installationId
      connection.repositoryFullName = repository.fullName
      connectionRepository.save(connection)
      retryFailing(connection, now)
    }
  }

  /** After an access token was replaced. The failing branches of its repositories are tried again right away. */
  @Transactional
  fun onAccessTokenChanged(accessTokenId: Long) {
    val now = currentDateProvider.date
    connectionRepository.findAllByAccessTokenId(accessTokenId).forEach { retryFailing(it, now) }
  }

  private fun retryFailing(
    connection: GitRepositoryConnection,
    now: Date,
  ) {
    connection.branches.forEach { mapping ->
      lockFresh(mapping)
      if (mapping.lastError == null) return@forEach
      if (connection.pushSchedule != GitPushSchedule.MANUAL) mapping.nextPushAt = now
      if (connection.pushSchedule == GitPushSchedule.MANUAL) endLostAccess(mapping)
      branchMappingRepository.save(mapping)
    }
  }

  /** No push comes by itself on a manual rhythm, so nothing else would end the failure. */
  private fun endLostAccess(mapping: GitBranchMapping) {
    if (mapping.lastError == Message.GIT_PROVIDER_ACCESS_LOST) mapping.clearFailure()
  }

  fun findLocked(branchMappingId: Long): GitBranchMapping? {
    return branchMappingRepository.findWithConnectionById(branchMappingId)?.also { lockFresh(it) }
  }

  /**
   * A push or a change may be storing to the same row right now. Saving writes every column, so
   * without the fresh row and the lock this write would put old values back.
   */
  private fun lockFresh(mapping: GitBranchMapping) {
    entityManager.refresh(mapping, LockModeType.PESSIMISTIC_WRITE)
  }

  companion object {
    private val POSTPONE: Duration = Duration.ofHours(1)
  }
}
