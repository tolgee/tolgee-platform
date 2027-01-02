package io.tolgee.batch

import io.tolgee.activity.PublicParamsProvider
import io.tolgee.activity.projectActivity.BranchScope
import jakarta.persistence.EntityManager
import org.springframework.stereotype.Component

@Component
class BatchActivityParamsProvider(
  private val entityManager: EntityManager,
) : PublicParamsProvider {
  override fun provide(
    revisionIds: List<Long>,
    branchScope: BranchScope,
    viewLanguageIds: Set<Long>?,
  ): Map<Long, Any?> {
    return entityManager
      .createQuery(
        """select bj.activityRevision.id, bj.params from BatchJob bj 
      where bj.activityRevision.id in :revisionIds      
    """,
        Array<Any?>::class.java,
      ).setParameter("revisionIds", revisionIds)
      .resultList
      .associate { (it[0] as Long) to withoutInternalParams(it[1]) }
  }

  private fun withoutInternalParams(params: Any?): Any? {
    if (params !is Map<*, *>) return params
    return params - "protectedReviewedLanguageIds"
  }
}
