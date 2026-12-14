package io.tolgee.repository.gitIntegration

import io.tolgee.model.gitIntegration.GitBranchMapping
import io.tolgee.model.gitIntegration.GitProvider
import jakarta.persistence.LockModeType
import org.springframework.context.annotation.Lazy
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Lock
import org.springframework.data.jpa.repository.Query
import org.springframework.stereotype.Repository
import java.util.Date

data class GitDueBranch(
  val organizationId: Long,
  val provider: GitProvider,
)

@Repository
@Lazy
interface GitBranchMappingRepository : JpaRepository<GitBranchMapping, Long> {
  @Query(
    """
    from GitBranchMapping m
      join fetch m.connection c
      left join fetch m.branch
    where m.id = :id and c.id = :connectionId and c.project.id = :projectId
  """,
  )
  fun findByProjectIdAndConnectionIdAndId(
    projectId: Long,
    connectionId: Long,
    id: Long,
  ): GitBranchMapping?

  @Query(
    """
    from GitBranchMapping m
      join fetch m.connection
      left join fetch m.branch
    where m.id = :id
  """,
  )
  fun findWithConnectionById(id: Long): GitBranchMapping?

  @Query(
    """
    from GitBranchMapping m
      join fetch m.connection c
    where c.project.id = :projectId
  """,
  )
  fun findAllByProjectId(projectId: Long): List<GitBranchMapping>

  /** The rows as they are now, each locked. A row that is being deleted is waited for and left out. */
  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("from GitBranchMapping m where m.connection.project.id = :projectId")
  fun findAllLockedByProjectId(projectId: Long): List<GitBranchMapping>

  fun findAllByBranchId(branchId: Long): List<GitBranchMapping>

  @Query(
    """
    select m.id from GitBranchMapping m
    where m.connection.project.id = :projectId and m.nextCheckAt is not null
  """,
  )
  fun findCheckedIdsByProjectId(projectId: Long): List<Long>

  /**
   * The branches that were pushed and have nothing to push as far as Tolgee knows, and the ones
   * that are paused because their files were changed in Git. A failing one is among them: no push
   * is due that could find out that its failure is over.
   */
  @Query(
    """
    select m.id from GitBranchMapping m
    where m.connection.project.id = :projectId
      and m.nextCheckAt is null
      and m.lastPushedAt is not null
      and (m.pullRequestState is null or m.pullRequestState = io.tolgee.model.gitIntegration.GitPullRequestState.MERGED)
      and (m.pendingSince is null or m.changedInGit = true)
  """,
  )
  fun findSettledIdsByProjectId(projectId: Long): List<Long>

  @Query(
    """
    select m.id from GitBranchMapping m
    where m.nextPushAt <= :now and m.connection.project.deletedAt is null
    order by m.nextPushAt
  """,
  )
  fun findDueIds(
    now: Date,
    pageable: Pageable,
  ): List<Long>

  @Query(
    """
    select new io.tolgee.repository.gitIntegration.GitDueBranch(
      m.connection.project.organizationOwner.id, m.connection.provider
    )
    from GitBranchMapping m
    where m.id = :id and m.nextPushAt <= :now and m.connection.project.deletedAt is null
  """,
  )
  fun findDue(
    id: Long,
    now: Date,
  ): GitDueBranch?

  @Query(
    """
    select m.id from GitBranchMapping m
    where m.nextCheckAt <= :now and m.connection.project.deletedAt is null
    order by m.nextCheckAt
  """,
  )
  fun findDueCheckIds(
    now: Date,
    pageable: Pageable,
  ): List<Long>

  @Query(
    """
    select new io.tolgee.repository.gitIntegration.GitDueBranch(
      m.connection.project.organizationOwner.id, m.connection.provider
    )
    from GitBranchMapping m
    where m.id = :id and m.nextCheckAt <= :now and m.connection.project.deletedAt is null
  """,
  )
  fun findDueCheck(
    id: Long,
    now: Date,
  ): GitDueBranch?
}
