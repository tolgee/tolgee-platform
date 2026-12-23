package io.tolgee.activity.iterceptor

import io.tolgee.activity.ActivityService
import io.tolgee.activity.EntityDescriptionProvider
import io.tolgee.activity.annotation.ActivityIgnoredProp
import io.tolgee.activity.annotation.ActivityLoggedEntity
import io.tolgee.activity.annotation.ActivityLoggedProp
import io.tolgee.activity.annotation.ActivityUrlHostOnly
import io.tolgee.activity.data.EntityDescriptionRef
import io.tolgee.activity.data.EntityDescriptionWithRelations
import io.tolgee.activity.data.ModifiedCollectionKey
import io.tolgee.activity.data.PropertyModification
import io.tolgee.activity.data.RevisionType
import io.tolgee.activity.propChangesProvider.PropChangesProvider
import io.tolgee.component.ActivityHolderProvider
import io.tolgee.events.OnProjectActivityEvent
import io.tolgee.model.EntityWithId
import io.tolgee.model.activity.ActivityDescribingEntity
import io.tolgee.model.activity.ActivityModifiedEntity
import io.tolgee.model.activity.ActivityRevision
import io.tolgee.model.branching.Branch
import io.tolgee.model.branching.BranchVersionedEntity
import io.tolgee.model.branching.EntityWithBranch
import io.tolgee.model.key.Key
import io.tolgee.util.extractEntityId
import io.tolgee.util.urlHostOnly
import jakarta.persistence.EntityManager
import jakarta.persistence.FlushModeType
import org.apache.commons.lang3.exception.ExceptionUtils.getRootCause
import org.hibernate.Transaction
import org.hibernate.collection.spi.AbstractPersistentCollection
import org.hibernate.engine.spi.TransactionCompletionCallbacks.AfterCompletionCallback
import org.hibernate.engine.spi.TransactionCompletionCallbacks.BeforeCompletionCallback
import org.hibernate.event.spi.EventSource
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.config.BeanDefinition.SCOPE_SINGLETON
import org.springframework.context.ApplicationContext
import org.springframework.context.annotation.Scope
import org.springframework.stereotype.Component
import java.util.concurrent.ConcurrentHashMap
import kotlin.reflect.KCallable
import kotlin.reflect.KProperty
import kotlin.reflect.full.hasAnnotation
import kotlin.reflect.jvm.javaField

@Component
@Scope(SCOPE_SINGLETON)
class InterceptedEventsManager(
  private val applicationContext: ApplicationContext,
  private val preCommitEventPublisher: PreCommitEventPublisher,
) {
  private val logger = LoggerFactory.getLogger(this::class.java)

  fun onAfterTransactionCompleted(tx: Transaction) {
    activityHolder.transactionRollbackOnly = tx.rollbackOnly
  }

  fun onCollectionModification(
    collection: Any?,
    key: Any?,
  ) {
    if (collection !is AbstractPersistentCollection<*> || collection !is Collection<*> || key !is Long) {
      return
    }

    val collectionOwner = collection.owner
    if (collectionOwner !is EntityWithId ||
      !collectionOwner::class.hasAnnotation<ActivityLoggedEntity>()
    ) {
      return
    }

    // Identify the field by invoking each collection-typed getter and
    // matching the returned collection by reference. We can't use
    // Hibernate's collection.role here because it is null when the
    // interceptor fires for not-yet-persisted owners.
    val ownerField =
      getCollectionMembers(collectionOwner)
        .find { it.callIfInitialized(collectionOwner) === collection }
        ?: return
    val fieldName = ownerField.name

    val provider = getChangesProvider(collectionOwner, fieldName) ?: return

    val storedSnapshotCollection = (collection.storedSnapshot as? HashMap<*, *>)?.values
    val stored = storedSnapshotCollection?.toList()

    val collectionKey =
      ModifiedCollectionKey(
        entityClass = collectionOwner::class.simpleName!!,
        entityId = collectionOwner.id,
        fieldName = fieldName,
      )
    val old =
      activityHolder.modifiedCollections.computeIfAbsent(collectionKey) {
        stored
      }

    val changes = provider.getChanges(old, collection) ?: return
    val activityModifiedEntity = getModifiedEntity(collectionOwner, RevisionType.MOD)

    activityModifiedEntity.modifications.put(fieldName, changes)

    activityModifiedEntity.setEntityDescription(collectionOwner)
    preCommitEventPublisher.onCollectionUpdate(
      collectionOwner,
      storedSnapshotCollection,
    )
  }

  private fun KCallable<*>.callIfInitialized(instance: Any?): Any? {
    try {
      return this.call(instance)
    } catch (e: Exception) {
      if (getRootCause(e) is UninitializedPropertyAccessException) {
        return null
      }
      throw e
    }
  }

  fun onFieldModificationsActivity(
    entity: Any?,
    currentState: Array<out Any>?,
    previousState: Array<out Any>?,
    propertyNames: Array<out String>?,
    revisionType: RevisionType,
  ) {
    if (!shouldHandleActivity(entity)) {
      return
    }

    entity as EntityWithId

    if (isAllIgnored(entity, currentState, previousState, propertyNames)) {
      return
    }

    // Check for forced revision type (e.g., for soft-delete patterns)
    val effectiveRevisionType =
      activityHolder.forcedRevisionTypes[entity::class to entity.id] ?: revisionType

    val activityModifiedEntity =
      getModifiedEntity(
        entity,
        effectiveRevisionType,
        currentState ?: previousState,
      )

    val loggedPreviousState = previousState.takeIf { effectiveRevisionType != RevisionType.ADD }
    val changesMap = getChangesMap(entity, currentState, loggedPreviousState, propertyNames)

    activityModifiedEntity.revisionType = effectiveRevisionType
    activityModifiedEntity.modifications.addAll(changesMap)

    activityModifiedEntity.setEntityDescription(entity)
  }

  /**
   * Logs an entity with its current description and branch, for changes Hibernate does not report.
   * An entity logged earlier in the same activity keeps its revision type.
   */
  fun logDescription(
    entity: EntityWithId,
    revisionType: RevisionType,
  ) {
    if (!shouldHandleActivity(entity)) return
    getModifiedEntity(entity, revisionType).setEntityDescription(entity)
  }

  private fun isAllIgnored(
    entity: EntityWithId,
    currentState: Array<out Any>?,
    previousState: Array<out Any>?,
    propertyNames: Array<out String>?,
  ): Boolean {
    val ignoredFields = getEntityIgnoredMembers(entity)

    return propertyNames.orEmpty().withIndex().none { (index, name) ->
      name !in ignoredFields && isChanged(currentState?.get(index), previousState?.get(index))
    }
  }

  // Collections are compared by identity only: equals() would load a lazy collection in the middle of a flush.
  private fun isChanged(
    current: Any?,
    previous: Any?,
  ): Boolean {
    if (current === previous) return false
    if (current is AbstractPersistentCollection<*> || previous is AbstractPersistentCollection<*>) return true
    return current != previous
  }

  private fun ActivityModifiedEntity.setEntityDescription(entity: EntityWithId) {
    val (rawData, rawRelations) = getChangeEntityDescription(entity, activityRevision)
    this.describingData =
      rawData?.let { data ->
        val compact =
          io.tolgee.activity.data
            .DescribingDataMap(this.entityClass)
        for ((k, v) in data) {
          if (!this.modifications.keys.contains(k)) compact.put(k, v)
        }
        compact
      }
    this.describingRelations =
      rawRelations?.let { rels ->
        val compact =
          io.tolgee.activity.data
            .DescribingRelationsMap(this.entityClass)
        rels.forEach { (k, v) -> compact.put(k, v) }
        compact
      }
  }

  private fun getModifiedEntity(
    entity: EntityWithId,
    revisionType: RevisionType,
    state: Array<out Any>? = null,
  ): ActivityModifiedEntity {
    val activityModifiedEntity =
      activityHolder.modifiedEntities
        .computeIfAbsent(entity::class) { mutableMapOf() }
        .computeIfAbsent(
          entity.id,
        ) {
          ActivityModifiedEntity(
            activityRevision,
            entity::class.simpleName!!,
            entity.id,
          ).also { it.revisionType = revisionType }
        }

    activityModifiedEntity.branchId = resolveBranchId(entity, revisionType, state)

    return activityModifiedEntity
  }

  private fun resolveBranchId(
    entity: EntityWithId,
    revisionType: RevisionType,
    state: Array<out Any>? = null,
  ): Long? {
    if (entity is Branch) {
      // Invalidate cache when a branch is created/modified/deleted
      try {
        defaultBranchIdCache.remove(entity.project.id)
      } catch (_: UninitializedPropertyAccessException) {
        // project not yet set on new branch
      }
      if (!revisionType.isDel()) {
        return entity.id
      }
    }

    if (entity is Key) {
      return extractEntityId(entity.branch)
    }

    // For BranchVersionedEntity find Key in the state array to avoid lazy loading
    if (entity is BranchVersionedEntity) {
      val key = state?.firstNotNullOfOrNull { it as? Key } ?: entity.resolveKey()
      return key?.let { extractEntityId(it.branch) }
    }

    val projectId = resolveProjectIdSafely(entity)
    return defaultBranchId(projectId)
  }

  private fun resolveProjectIdSafely(entity: EntityWithId): Long? {
    return try {
      (entity as? EntityWithBranch)?.resolveProject()?.id
    } catch (_: Exception) {
      null
    }
  }

  private val defaultBranchIdCache = ConcurrentHashMap<Long, Long>()

  private fun defaultBranchId(projectId: Long?): Long? {
    if (projectId == null) {
      return null
    }
    val cached =
      defaultBranchIdCache.computeIfAbsent(projectId) {
        entityManager
          .createQuery(
            """
            select b.id
            from Branch b
            where b.project.id = :projectId
              and b.isDefault = true
              and b.deletedAt is null
            """,
            Long::class.java,
          ).setParameter("projectId", projectId)
          .setFlushMode(FlushModeType.COMMIT)
          .resultList
          .firstOrNull() ?: NO_DEFAULT_BRANCH
      }
    return if (cached == NO_DEFAULT_BRANCH) null else cached
  }

  private fun getChangeEntityDescription(
    entity: EntityWithId,
    activityRevision: ActivityRevision,
  ): Pair<Map<String, Any?>?, Map<String, EntityDescriptionRef>?> {
    val rootDescription =
      applicationContext.getBean(EntityDescriptionProvider::class.java).getDescriptionWithRelations(
        entity,
      )
    val relations =
      rootDescription
        ?.relations
        ?.map { it.key to compressRelation(it.value, activityRevision) }
        ?.toMap()

    return (rootDescription?.data to relations)
  }

  private fun compressRelation(
    value: EntityDescriptionWithRelations,
    activityRevision: ActivityRevision,
  ): EntityDescriptionRef {
    val activityDescribingEntity =
      activityHolder
        .getDescribingRelationFromCache(value.entityId, value.entityClass) {
          val compressedRelations =
            value.relations
              .map { relation ->
                relation.key to compressRelation(relation.value, activityRevision)
              }.toMap()

          val activityDescribingEntity =
            ActivityDescribingEntity(
              activityRevision,
              value.entityClass,
              value.entityId,
            )

          activityDescribingEntity.data = value.data
          activityDescribingEntity.describingRelations = compressedRelations
          activityRevision.describingRelations.add(activityDescribingEntity)

          activityDescribingEntity
        }
    return EntityDescriptionRef(activityDescribingEntity.entityClass, activityDescribingEntity.entityId)
  }

  private fun getChangesMap(
    entity: Any,
    currentState: Array<out Any>?,
    previousState: Array<out Any>?,
    propertyNames: Array<out String>?,
  ): Map<String, PropertyModification> {
    if (propertyNames == null) {
      return mapOf()
    }

    return propertyNames
      .asSequence()
      .mapIndexedNotNull { idx, propertyName ->
        val old = previousState?.get(idx)
        val new = currentState?.get(idx)
        val provider = getChangesProvider(entity, propertyName) ?: return@mapIndexedNotNull null
        val changes = provider.getChanges(old, new) ?: return@mapIndexedNotNull null
        propertyName to withUrlReducedToHost(entity, propertyName, changes)
      }.toMap()
  }

  fun getChangesProvider(
    entity: Any,
    propertyName: String,
  ): PropChangesProvider? {
    val perClass = providerCache.computeIfAbsent(entity::class.java) { ConcurrentHashMap() }
    val cached =
      perClass.computeIfAbsent(propertyName) {
        val annotation = getEntityAnnotatedMembers(entity)[propertyName] ?: return@computeIfAbsent NO_PROVIDER
        applicationContext.getBean(annotation.modificationProvider.java)
      }
    return cached.takeUnless { it === NO_PROVIDER }
  }

  private fun getEntityAnnotatedMembers(entity: Any): Map<String, ActivityLoggedProp> {
    return annotatedMembersCache.computeIfAbsent(entity::class.java) {
      entity::class
        .members
        .mapNotNull {
          if (it !is KProperty<*>) return@mapNotNull null
          val annotation = it.javaField?.getAnnotation(ActivityLoggedProp::class.java) ?: return@mapNotNull null
          it.name to annotation
        }.toMap()
    }
  }

  private fun getEntityIgnoredMembers(entity: Any): Set<String> {
    return ignoredMembersCache.computeIfAbsent(entity::class.java) {
      namesOfMembersAnnotatedWith(entity, ActivityIgnoredProp::class.java)
    }
  }

  private fun withUrlReducedToHost(
    entity: Any,
    propertyName: String,
    changes: PropertyModification,
  ): PropertyModification {
    if (propertyName in getEntityUrlHostOnlyMembers(entity)) {
      return PropertyModification(urlHostOnly(changes.old), urlHostOnly(changes.new))
    }
    return changes
  }

  private fun getEntityUrlHostOnlyMembers(entity: Any): Set<String> {
    return urlHostOnlyMembersCache.computeIfAbsent(entity::class.java) {
      namesOfMembersAnnotatedWith(entity, ActivityUrlHostOnly::class.java)
    }
  }

  private fun namesOfMembersAnnotatedWith(
    entity: Any,
    annotation: Class<out Annotation>,
  ): Set<String> {
    return entity::class
      .members
      .filter { it is KProperty<*> && (it.javaField?.isAnnotationPresent(annotation) ?: false) }
      .map { it.name }
      .toSet()
  }

  private val annotatedMembersCache: ConcurrentHashMap<Class<*>, Map<String, ActivityLoggedProp>> = ConcurrentHashMap()
  private val ignoredMembersCache: ConcurrentHashMap<Class<*>, Set<String>> = ConcurrentHashMap()
  private val urlHostOnlyMembersCache: ConcurrentHashMap<Class<*>, Set<String>> = ConcurrentHashMap()
  private val collectionMembersCache: ConcurrentHashMap<Class<*>, List<KCallable<*>>> = ConcurrentHashMap()
  private val providerCache: ConcurrentHashMap<Class<*>, ConcurrentHashMap<String, PropChangesProvider>> =
    ConcurrentHashMap()

  private fun getCollectionMembers(entity: Any): List<KCallable<*>> {
    return collectionMembersCache.computeIfAbsent(entity::class.java) {
      entity::class
        .members
        .filter { member ->
          if (member !is KProperty<*>) return@filter false
          if (member.parameters.size != 1) return@filter false
          val fieldType = member.javaField?.type ?: return@filter false
          Collection::class.java.isAssignableFrom(fieldType) ||
            Map::class.java.isAssignableFrom(fieldType)
        }
    }
  }

  private fun shouldHandleActivity(entity: Any?) =
    entity is EntityWithId &&
      entity::class.hasAnnotation<ActivityLoggedEntity>() &&
      !entity.disableActivityLogging

  private val activityRevision: ActivityRevision
    get() {
      initActivityHolder()
      return activityHolder.activityRevision
    }

  fun initActivityHolder() {
    if (!activityHolder.activityRevision.isInitializedByInterceptor) {
      initializeActivityRevision()
      registerResetOnRollback()
      registerBeforeCompletion()
    }
  }

  private fun initializeActivityRevision() {
    activityHolder.activityRevision.also { revision ->
      ActivityRevisionInitializer(applicationContext, revision, activityHolder).initialize()
    }
  }

  private fun registerResetOnRollback() {
    val registeredFor = activityHolder.activityRevision
    entityManager.unwrap(EventSource::class.java).actionQueue.registerCallback(
      AfterCompletionCallback { success, _ ->
        if (!success && activityHolder.activityRevision === registeredFor) {
          activityHolder.resetAfterRollback()
        }
      },
    )
  }

  private fun registerBeforeCompletion() {
    val registeredFor = activityHolder.activityRevision
    entityManager.unwrap(EventSource::class.java).actionQueue.registerCallback(
      BeforeCompletionCallback {
        if (it.transaction.isActive) {
          if (!activityHolder.enableAutoCompletion) {
            return@BeforeCompletionCallback
          }
          val activityRevision = activityHolder.activityRevision
          if (activityRevision !== registeredFor) {
            return@BeforeCompletionCallback
          }
          logger.debug("Publishing project activity event")
          try {
            publishOnActivityEvent(activityRevision)
            entityManager.flush()
            entityManager.clear()
            activityService.storeActivityData(activityRevision, activityHolder.modifiedEntities)
            activityHolder.afterActivityFlushed?.invoke()
          } catch (e: Throwable) {
            logger.error("Error while publishing project activity event", e)
            throw e
          }
        }
      },
    )
  }

  private fun publishOnActivityEvent(activityRevision: ActivityRevision) {
    applicationContext.publishEvent(
      OnProjectActivityEvent(
        activityRevision,
        activityHolder.modifiedEntities,
        activityHolder.utmData,
        activityHolder.businessEventData,
      ),
    )
  }

  private val entityManager: EntityManager by lazy {
    applicationContext.getBean(EntityManager::class.java)
  }

  private val activityService: ActivityService by lazy {
    applicationContext.getBean(ActivityService::class.java)
  }

  private val activityHolderProvider: ActivityHolderProvider by lazy {
    applicationContext.getBean(ActivityHolderProvider::class.java)
  }

  private val activityHolder
    get() = activityHolderProvider.getActivityHolder()

  companion object {
    // Sentinel value for "queried but no default branch found"
    private const val NO_DEFAULT_BRANCH = -1L

    /** Sentinel for [providerCache] entries that have no provider — ConcurrentHashMap doesn't allow nulls. */
    private val NO_PROVIDER: PropChangesProvider =
      object : PropChangesProvider {
        override fun getChanges(
          old: Any?,
          new: Any?,
        ) = null
      }
  }
}
