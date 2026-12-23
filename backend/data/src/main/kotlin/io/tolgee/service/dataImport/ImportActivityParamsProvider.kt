package io.tolgee.service.dataImport

import io.tolgee.activity.PublicParamsProvider
import io.tolgee.activity.data.RevisionType
import io.tolgee.model.key.Key
import io.tolgee.model.translation.Translation
import jakarta.persistence.EntityManager
import org.springframework.stereotype.Component

/**
 * An import can also delete or edit keys, so the counts of modified entities don't say how much was imported.
 * The names must match the parameters of the translated activity titles.
 */
@Component
class ImportActivityParamsProvider(
  private val entityManager: EntityManager,
) : PublicParamsProvider {
  override fun provide(revisionIds: List<Long>): Map<Long, Any?> =
    entityManager
      .createQuery(
        """
        select me.activityRevision.id,
          sum(case when me.entityClass = :keyClass and me.revisionType = :added then 1 else 0 end),
          sum(case when me.entityClass = :translationClass and me.revisionType <> :deleted then 1 else 0 end)
        from ActivityModifiedEntity me
        where me.activityRevision.id in :revisionIds
          and me.entityClass in (:keyClass, :translationClass)
          and cast(empty_json(me.modifications) as boolean) = false
        group by me.activityRevision.id
        """,
        Array<Any?>::class.java,
      ).setParameter("revisionIds", revisionIds)
      .setParameter("keyClass", Key::class.simpleName)
      .setParameter("translationClass", Translation::class.simpleName)
      .setParameter("added", RevisionType.ADD)
      .setParameter("deleted", RevisionType.DEL)
      .resultList
      .associate { it[0] as Long to mapOf("KeyCount" to it[1], "TranslationCount" to it[2]) }
}
