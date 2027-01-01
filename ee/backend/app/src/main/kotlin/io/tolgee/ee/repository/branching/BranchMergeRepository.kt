package io.tolgee.ee.repository.branching

import io.tolgee.dtos.queryResults.branching.BranchMergeView
import io.tolgee.model.branching.BranchMerge
import io.tolgee.repository.branching.BranchMergeRepositoryOss
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query

interface BranchMergeRepository : BranchMergeRepositoryOss {
  @Modifying
  @Query(
    """
      update BranchMerge bm set bm.sourceRevision = -1
      where bm.mergedAt is null and bm.sourceBranch.id in (select b.id from Branch b where b.project.id = :projectId)
    """,
  )
  fun markOpenMergesOutdated(projectId: Long)

  @Modifying
  @Query(
    "update BranchMerge bm set bm.sourceRevision = -1 where bm.mergedAt is null and bm.targetBranch.id = :branchId",
  )
  fun markOpenMergesIntoOutdated(branchId: Long)

  @Query(
    """
      select bm from BranchMerge bm 
      join fetch bm.sourceBranch sb
      where sb.project.id = :projectId and bm.id = :mergeId and bm.mergedAt IS NULL
    """,
  )
  fun findActiveMerge(
    projectId: Long,
    mergeId: Long,
  ): BranchMerge?

  @Query(
    """
      select bm from BranchMerge bm 
      join fetch bm.sourceBranch sb
      join fetch bm.targetBranch tb
      left join fetch bm.changes ch
      where sb.project.id = :projectId and bm.id = :mergeId and bm.mergedAt IS NULL
    """,
  )
  fun findActiveMergeFull(
    projectId: Long,
    mergeId: Long,
  ): BranchMerge?

  @Query(
    """
      select bm from BranchMerge bm 
      join fetch bm.sourceBranch sb
      where sb.project.id = :projectId and bm.id = :mergeId
    """,
  )
  fun findMerge(
    projectId: Long,
    mergeId: Long,
  ): BranchMerge?

  @Query(
    """
    select new io.tolgee.dtos.queryResults.branching.BranchMergeView(
      bm.id,
      sb,
      tb,
      bm.mergedAt,
      case when sb.revision = bm.sourceRevision and tb.revision = bm.targetRevision then true else false end,
      count(case when ch.change = io.tolgee.model.enums.BranchKeyMergeChangeType.ADD and ch.excluded = false then 1 end),
      count(case when ch.change = io.tolgee.model.enums.BranchKeyMergeChangeType.DELETE and ch.excluded = false then 1 end),
      count(case when ch.change = io.tolgee.model.enums.BranchKeyMergeChangeType.UPDATE and ch.excluded = false then 1 end),
      count(case when ch.change = io.tolgee.model.enums.BranchKeyMergeChangeType.CONFLICT and ch.resolution IS NULL and ch.excluded = false then 1 end),
      count(case when ch.change = io.tolgee.model.enums.BranchKeyMergeChangeType.CONFLICT and ch.resolution IS NOT NULL and ch.excluded = false then 1 end),
      count(case when ch.excluded = true then 1 end),
      count(case when ch.change = io.tolgee.model.enums.BranchKeyMergeChangeType.ADD and ch.excluded = true then 1 end),
      count(case when ch.change = io.tolgee.model.enums.BranchKeyMergeChangeType.DELETE and ch.excluded = true then 1 end),
      count(case when ch.change = io.tolgee.model.enums.BranchKeyMergeChangeType.UPDATE and ch.excluded = true then 1 end),
      count(case when ch.change = io.tolgee.model.enums.BranchKeyMergeChangeType.CONFLICT and ch.excluded = true then 1 end),
      (
        select count(t)
        from Task t
        where (
          t.branch.id = sb.id
          or (t.branch is null and sb.isDefault = true)
        )
          and t.state in (
            io.tolgee.model.enums.TaskState.NEW,
            io.tolgee.model.enums.TaskState.IN_PROGRESS
          )
      ),
      bm.filters,
      exists (select 1 from Branch child where child.originBranch.id = sb.id and child.deletedAt is null),
      bm.previewVersion
    )
    from BranchMerge bm
      join bm.sourceBranch sb
      join bm.targetBranch tb
      left join bm.changes ch on ch.hiddenByFilters = false
    where sb.project.id = :projectId
      and bm.id = :branchMergeId
    group by bm.id, sb, tb
    """,
  )
  fun findBranchMergeView(
    projectId: Long,
    branchMergeId: Long,
  ): BranchMergeView?

  @Query(
    value = """
    select new io.tolgee.dtos.queryResults.branching.BranchMergeView(
      bm.id,
      sb,
      tb,
      bm.mergedAt,
      case when sb.revision = bm.sourceRevision and tb.revision = bm.targetRevision then true else false end,
      count(case when ch.change = io.tolgee.model.enums.BranchKeyMergeChangeType.ADD and ch.excluded = false then 1 end),
      count(case when ch.change = io.tolgee.model.enums.BranchKeyMergeChangeType.DELETE and ch.excluded = false then 1 end),
      count(case when ch.change = io.tolgee.model.enums.BranchKeyMergeChangeType.UPDATE and ch.excluded = false then 1 end),
      count(case when ch.change = io.tolgee.model.enums.BranchKeyMergeChangeType.CONFLICT and ch.resolution IS NULL and ch.excluded = false then 1 end),
      count(case when ch.change = io.tolgee.model.enums.BranchKeyMergeChangeType.CONFLICT and ch.resolution IS NOT NULL and ch.excluded = false then 1 end),
      count(case when ch.excluded = true then 1 end),
      count(case when ch.change = io.tolgee.model.enums.BranchKeyMergeChangeType.ADD and ch.excluded = true then 1 end),
      count(case when ch.change = io.tolgee.model.enums.BranchKeyMergeChangeType.DELETE and ch.excluded = true then 1 end),
      count(case when ch.change = io.tolgee.model.enums.BranchKeyMergeChangeType.UPDATE and ch.excluded = true then 1 end),
      count(case when ch.change = io.tolgee.model.enums.BranchKeyMergeChangeType.CONFLICT and ch.excluded = true then 1 end),
      (
        select count(t)
        from Task t
        where (
          t.branch.id = sb.id
          or (t.branch is null and sb.isDefault = true)
        )
          and t.state in (
            io.tolgee.model.enums.TaskState.NEW,
            io.tolgee.model.enums.TaskState.IN_PROGRESS
          )
      ),
      bm.filters,
      exists (select 1 from Branch child where child.originBranch.id = sb.id and child.deletedAt is null),
      bm.previewVersion
    )
    from BranchMerge bm
      join bm.sourceBranch sb
      join bm.targetBranch tb
      left join bm.changes ch on ch.hiddenByFilters = false
    where sb.project.id = :projectId
    group by bm.id, sb, tb
    order by bm.createdAt desc
    """,
    countQuery = """
    select count(bm)
    from BranchMerge bm
      join bm.sourceBranch sb
    where sb.project.id = :projectId
    """,
  )
  fun findBranchMerges(
    projectId: Long,
    pageable: Pageable,
  ): Page<BranchMergeView>

  /** Load the merge only after this: an entity loaded before would miss what the previous owner of the lock did. */
  @Query(
    nativeQuery = true,
    value = """
    select bm.id from branch_merge bm
    join branch b on b.id = bm.source_branch_id
    where bm.id = :mergeId and b.project_id = :projectId
    for update of bm
    """,
  )
  fun lock(
    projectId: Long,
    mergeId: Long,
  ): Long?

  fun findAllBySourceBranchIdOrTargetBranchId(
    sourceBranchId: Long,
    targetBranchId: Long,
  ): List<BranchMerge>
}
