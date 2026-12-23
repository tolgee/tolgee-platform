package io.tolgee.activity

import io.tolgee.activity.data.EntityDescriptionRef
import io.tolgee.model.activity.ActivityDescribingEntity
import io.tolgee.model.activity.ActivityModifiedEntity
import io.tolgee.model.activity.ActivityRevision
import io.tolgee.model.branching.Branch
import io.tolgee.model.key.Key
import io.tolgee.model.key.KeyMeta
import io.tolgee.model.key.Namespace
import jakarta.persistence.EntityManager

class TagActivitySnapshot(
  private val entityManager: EntityManager,
  private val projectId: Long,
) {
  fun get(): List<String> =
    revisionsExceptTestDataSetup().flatMap { revision ->
      listOf("${revision.type} by ${authorOf(revision)}") +
        modifiedEntities(revision).map { it.render() }.sorted() +
        describingEntities(revision).map { it.render() }.sorted()
    }

  private fun revisionsExceptTestDataSetup() =
    entityManager
      .createQuery(
        "from ActivityRevision r where r.projectId = :projectId and r.type is not null order by r.id",
        ActivityRevision::class.java,
      ).setParameter("projectId", projectId)
      .resultList

  private fun authorOf(revision: ActivityRevision): String {
    if (revision.authorId == null) return "nobody"
    return "user"
  }

  private fun modifiedEntities(revision: ActivityRevision) =
    entityManager
      .createQuery("from ActivityModifiedEntity e where e.activityRevision = :r", ActivityModifiedEntity::class.java)
      .setParameter("r", revision)
      .resultList

  private fun describingEntities(revision: ActivityRevision) =
    entityManager
      .createQuery(
        "from ActivityDescribingEntity e where e.activityRevision = :r",
        ActivityDescribingEntity::class.java,
      ).setParameter("r", revision)
      .resultList

  private fun ActivityModifiedEntity.render(): String {
    val changes =
      modifications.entries.sortedBy { it.key }.joinToString { (name, change) ->
        "$name ${change.old.render()} -> ${change.new.render()}"
      }
    return "  $revisionType ${nameOf(entityClass, entityId)}: $changes" +
      " | data ${describingData?.toSortedMap()} | relations ${describingRelations.render()}" +
      branchId?.let { " | ${nameOf("Branch", it)}" }.orEmpty()
  }

  private fun ActivityDescribingEntity.render() =
    "  described by ${nameOf(entityClass, entityId)}: ${data.toSortedMap()} | relations ${describingRelations.render()}"

  private fun Any?.render(): String = (this as? Collection<*>)?.map { it.toString() }?.sorted()?.toString() ?: "$this"

  private fun Map<String, EntityDescriptionRef>?.render() =
    this?.entries?.sortedBy { it.key }?.map { "${it.key}=${nameOf(it.value.entityClass, it.value.entityId)}" }

  private fun nameOf(
    entityClass: String,
    entityId: Long,
  ): String {
    val name =
      when (entityClass) {
        "KeyMeta" -> entityManager.find(KeyMeta::class.java, entityId)?.key?.name
        "Key" -> entityManager.find(Key::class.java, entityId)?.name
        "Namespace" -> entityManager.find(Namespace::class.java, entityId)?.name
        "Branch" -> entityManager.find(Branch::class.java, entityId)?.name
        else -> null
      }
    return "$entityClass(${name ?: "?"})"
  }
}
