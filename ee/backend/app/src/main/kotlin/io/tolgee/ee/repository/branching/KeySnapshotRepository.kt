package io.tolgee.ee.repository.branching

import io.tolgee.model.branching.snapshot.KeySnapshot
import io.tolgee.repository.branching.KeySnapshotRepositoryOss
import org.springframework.data.jpa.repository.EntityGraph
import org.springframework.data.jpa.repository.Query
import org.springframework.stereotype.Repository

@Repository
interface KeySnapshotRepository : KeySnapshotRepositoryOss {
  @EntityGraph(attributePaths = ["translations", "keyMetaSnapshot"])
  fun findAllByBranchId(branchId: Long): List<KeySnapshot>

  @EntityGraph(attributePaths = ["translations", "keyMetaSnapshot"])
  fun findAllByIdIn(ids: Collection<Long>): List<KeySnapshot>

  @EntityGraph(attributePaths = ["translations", "keyMetaSnapshot"])
  @Query(
    """
    from KeySnapshot s
    where s.branch.id = :branchId
      and not exists (
        select 1 from Key k
        where k.id in (s.originalKeyId, s.branchKeyId) and k.deletedAt is null
      )
    """,
  )
  fun findAllWithBothKeysGone(branchId: Long): List<KeySnapshot>

  fun deleteAllByBranchId(branchId: Long)
}
