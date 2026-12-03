package io.tolgee.ee.service.gitIntegration

import io.tolgee.component.CurrentDateProvider
import io.tolgee.ee.component.gitIntegration.GitHubRepository
import io.tolgee.ee.component.gitIntegration.GitPushTiming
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
      // A push may be storing its result on the same row right now.
      entityManager.refresh(mapping, LockModeType.PESSIMISTIC_WRITE)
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
    mapping.nextPushAt = Date(currentDateProvider.date.time + POSTPONE.toMillis())
    branchMappingRepository.save(mapping)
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
      connection.branches.filter { it.lastError != null }.forEach { mapping ->
        mapping.nextPushAt = now
        branchMappingRepository.save(mapping)
      }
    }
  }

  companion object {
    private val POSTPONE: Duration = Duration.ofHours(1)
  }
}
