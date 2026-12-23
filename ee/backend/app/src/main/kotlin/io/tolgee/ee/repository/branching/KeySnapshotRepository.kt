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
  @Query(
    """
      select ks from KeySnapshot ks
      where ks.branch.id = :branchId
        and (ks.originalKeyId in :targetKeyIds or ks.branchKeyId in :sourceKeyIds)
    """,
  )
  fun findAllOfKeys(
    branchId: Long,
    sourceKeyIds: Collection<Long>,
    targetKeyIds: Collection<Long>,
  ): List<KeySnapshot>

  fun deleteAllByBranchId(branchId: Long)
}
