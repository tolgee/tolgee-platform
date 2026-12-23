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
        and (ks.originalKeyId in :keyIds or ks.branchKeyId in :keyIds or ks.name in :keyNames)
    """,
  )
  fun findAllOfKeys(
    branchId: Long,
    keyIds: Collection<Long>,
    keyNames: Collection<String>,
  ): List<KeySnapshot>

  fun deleteAllByBranchId(branchId: Long)
}
