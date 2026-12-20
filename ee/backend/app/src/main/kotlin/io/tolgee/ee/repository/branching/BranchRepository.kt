package io.tolgee.ee.repository.branching

import io.tolgee.ee.data.branching.KeySignature
import io.tolgee.model.branching.Branch
import io.tolgee.repository.branching.BranchRepositoryOss
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import org.springframework.stereotype.Repository

@Repository
interface BranchRepository : BranchRepositoryOss {
  @Query(
    """
    select distinct b
    from Branch b
      left join fetch b.merges
      left join fetch b.updates
    where b.project.id = :projectId and b.deletedAt IS NULL
      and (
        :search is null
        or (:literalSearch = false and lower(b.name) like lower(concat('%', cast(:search AS text), '%')))
        or (:literalSearch = true and locate(lower(cast(:search AS text)), lower(b.name)) > 0)
      )
    order by b.isDefault desc, b.createdAt desc, b.id desc
  """,
  )
  fun getAllProjectBranches(
    projectId: Long,
    page: Pageable?,
    search: String?,
    literalSearch: Boolean = false,
  ): Page<Branch>

  @Query(
    """
    select b
    from Branch b
      left join fetch b.merges
      left join fetch b.updates
    where b.project.id = :projectId and b.id = :branchId and b.deletedAt IS NULL
  """,
  )
  fun findActiveWithLatestMerge(
    projectId: Long,
    branchId: Long,
  ): Branch?

  @Query(
    """
    select b
    from Branch b
    where b.project.id = :projectId and b.id = :branchId and b.deletedAt IS NULL
    """,
  )
  fun findByProjectIdAndId(
    projectId: Long,
    branchId: Long,
  ): Branch?

  @Query(
    """
    select case when count(b) > 0 then true else false end
    from Branch b
    where b.originBranch.id = :branchId and b.deletedAt IS NULL
    """,
  )
  fun existsActiveByOriginBranchId(branchId: Long): Boolean

  @Modifying
  @Query("update Branch b set b.originRevision = :originRevision where b.id = :branchId")
  fun setOriginRevision(
    branchId: Long,
    originRevision: Int,
  )

  @Modifying
  @Query("update Branch b set b.mergedRevision = :mergedRevision where b.id = :branchId")
  fun setMergedRevision(
    branchId: Long,
    mergedRevision: Int,
  )

  @Query(
    """
    select new io.tolgee.ee.data.branching.KeySignature(ns.name, k.name)
    from Key k
    left join k.namespace ns
    where k.project.id = :projectId
      and k.name in :names
      and k.deletedAt is null
      and (k.branch.id = :branchId or (:isDefault = true and k.branch is null))
    """,
  )
  fun findLiveKeySignatures(
    projectId: Long,
    branchId: Long,
    isDefault: Boolean,
    names: Collection<String>,
  ): List<KeySignature>
}
