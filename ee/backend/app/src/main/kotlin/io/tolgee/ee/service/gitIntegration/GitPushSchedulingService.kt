package io.tolgee.ee.service.gitIntegration

import io.tolgee.component.CurrentDateProvider
import io.tolgee.ee.component.gitIntegration.GitHubRepository
import io.tolgee.ee.component.gitIntegration.GitPushTiming
import io.tolgee.model.gitIntegration.GitBranchMapping
import io.tolgee.model.gitIntegration.GitPushSchedule
import io.tolgee.repository.gitIntegration.GitBranchMappingRepository
import io.tolgee.repository.gitIntegration.GitRepositoryConnectionRepository
import jakarta.persistence.EntityManager
import jakarta.persistence.LockModeType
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
) {
  @Transactional
  fun markChanged(projectId: Long) {
    val now = currentDateProvider.date
    branchMappingRepository.findAllByProjectId(projectId).forEach { mapping ->
      lockFresh(mapping)
      mapping.pendingSince = mapping.pendingSince ?: now
      mapping.lastChangeAt = now
      mapping.nextPushAt =
        GitPushTiming.nextPushAt(
          now = now,
          schedule = mapping.connection.pushSchedule,
          pendingSince = mapping.pendingSince,
          lastPushedAt = mapping.lastPushedAt,
          lastFailedAt = mapping.lastFailedAt,
          failedAttempts = mapping.failedAttempts,
        )
      branchMappingRepository.save(mapping)
    }
  }

  fun findDueIds(): List<Long> = branchMappingRepository.findDueIds(currentDateProvider.date)

  /** The organization of a branch that is due, or null when it is not due or no longer connected. */
  fun findDueOrganizationId(branchMappingId: Long): Long? {
    return branchMappingRepository.findDueOrganizationId(branchMappingId, currentDateProvider.date)
  }

  /** The checker could not push now, for a reason that has nothing to do with the repository. */
  @Transactional
  fun postpone(branchMappingId: Long) {
    val mapping = branchMappingRepository.findById(branchMappingId).orElse(null) ?: return
    lockFresh(mapping)
    mapping.nextPushAt = Date(currentDateProvider.date.time + POSTPONE.toMillis())
    branchMappingRepository.save(mapping)
  }

  fun findDueCheckIds(): List<Long> = branchMappingRepository.findDueCheckIds(currentDateProvider.date)

  /** The organization of a branch whose check is due, or null when it is not due or no longer connected. */
  fun findDueCheckOrganizationId(branchMappingId: Long): Long? {
    return branchMappingRepository.findDueCheckOrganizationId(branchMappingId, currentDateProvider.date)
  }

  @Transactional
  fun postponeCheck(branchMappingId: Long) {
    val mapping = branchMappingRepository.findById(branchMappingId).orElse(null) ?: return
    lockFresh(mapping)
    mapping.nextCheckAt = Date(currentDateProvider.date.time + POSTPONE.toMillis())
    branchMappingRepository.save(mapping)
  }

  /**
   * Something became due without a change in Tolgee: translation files changed on the target
   * branch, or a pull request that held changes back was released or merged. It is planned like a
   * change, so a manual connection only shows that something waits. The caller holds the row.
   */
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
    connectionRepository.findAllByOrganizationIdAndRepositoryIdIn(organizationId, byId.keys).forEach { connection ->
      val repository = byId.getValue(connection.repositoryId)
      connection.installationId = repository.installationId
      connection.repositoryFullName = repository.fullName
      connectionRepository.save(connection)
      if (connection.pushSchedule == GitPushSchedule.MANUAL) return@forEach
      connection.branches.forEach { mapping ->
        lockFresh(mapping)
        if (mapping.lastError == null) return@forEach
        mapping.nextPushAt = now
        branchMappingRepository.save(mapping)
      }
    }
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
