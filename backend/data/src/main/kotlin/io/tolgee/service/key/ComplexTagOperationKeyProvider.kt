package io.tolgee.service.key

import io.tolgee.dtos.request.ComplexTagKeysRequest
import io.tolgee.dtos.request.KeyId
import io.tolgee.model.Project_
import io.tolgee.model.branching.Branch_
import io.tolgee.model.key.Key
import io.tolgee.model.key.Key_
import io.tolgee.model.key.Namespace_
import jakarta.persistence.EntityManager
import jakarta.persistence.criteria.JoinType
import org.springframework.context.ApplicationContext

class ComplexTagOperationKeyProvider(
  private val projectId: Long,
  private val request: ComplexTagKeysRequest,
  private val branch: String?,
  private val applicationContext: ApplicationContext,
) {
  val filteredKeyIds: List<Long>
    get() = partitionedKeyIds.first

  val restKeyIds: List<Long>
    get() = partitionedKeyIds.second

  /**
   * The key filters are matched here and not in SQL: the CLI sends every key extracted from the code, and a query
   * with a condition per key does not scale.
   */
  private val partitionedKeyIds: Pair<List<Long>, List<Long>> by lazy {
    val included = request.filterKeys?.let { KeyMatcher(it) }
    val excluded = request.filterKeysNot?.let { KeyMatcher(it) }
    val (filtered, rest) =
      branchKeys.partition { key ->
        included?.matches(key) != false &&
          excluded?.matches(key) != true &&
          keyIdsFilteredByTag?.contains(key.id) != false
      }
    filtered.map { it.id } to rest.map { it.id }
  }

  private val branchKeys: List<BranchKey> by lazy {
    val cb = entityManager.criteriaBuilder
    val query = cb.createQuery(BranchKey::class.java)
    val root = query.from(Key::class.java)
    val branchJoin = root.join(Key_.branch, JoinType.LEFT)
    val namespaceJoin = root.join(Key_.namespace, JoinType.LEFT)
    entityManager
      .createQuery(
        query
          .select(
            cb.construct(
              BranchKey::class.java,
              root.get(Key_.id),
              root.get(Key_.name),
              namespaceJoin.get(Namespace_.name),
            ),
          ).where(
            cb.and(
              cb.equal(root.get(Key_.project).get(Project_.id), projectId),
              if (branch.isNullOrEmpty()) {
                cb.or(
                  branchJoin.get(Branch_.id).isNull,
                  cb.isTrue(branchJoin.get(Branch_.isDefault)),
                )
              } else {
                cb.and(
                  cb.equal(branchJoin.get(Branch_.name), cb.literal(branch)),
                  cb.isNull(branchJoin.get(Branch_.deletedAt)),
                )
              },
            ),
          ),
      ).resultList
  }

  private val keyIdsFilteredByTag: Set<Long>? by lazy {
    if (request.filterTag == null && request.filterTagNot == null) return@lazy null
    taggedKeyIdsProvider.getFilteredKeys(projectId, request.filterTag, request.filterTagNot).toHashSet()
  }

  private val entityManager: EntityManager
    get() = applicationContext.getBean(EntityManager::class.java)

  private val taggedKeyIdsProvider: TaggedKeyIdsProvider
    get() = applicationContext.getBean(TaggedKeyIdsProvider::class.java)

  data class BranchKey(
    val id: Long,
    val name: String,
    val namespace: String?,
  )

  private class KeyMatcher(
    keys: List<KeyId>,
  ) {
    private val ids = keys.mapNotNullTo(HashSet()) { it.id }
    private val names = keys.filter { it.id == null }.mapTo(HashSet()) { it.namespace to it.name }

    fun matches(key: BranchKey) = key.id in ids || (key.namespace to key.name) in names
  }
}
