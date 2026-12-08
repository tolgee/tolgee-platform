package io.tolgee.activity

import io.tolgee.activity.projectActivity.BranchScope
import jakarta.persistence.EntityManager
import org.springframework.stereotype.Component

/** The merge is not a change of an entity, so what the entry shows is stored in its meta. */
@Component
class GitPullRequestMergedParamsProvider(
  private val entityManager: EntityManager,
) : PublicParamsProvider {
  override fun provide(
    revisionIds: List<Long>,
    branchScope: BranchScope,
  ): Map<Long, Any?> {
    return entityManager
      .createQuery("select r.id, r.meta from ActivityRevision r where r.id in :revisionIds", Array<Any?>::class.java)
      .setParameter("revisionIds", revisionIds)
      .resultList
      .associate { row -> row[0] as Long to row[1] }
  }
}
