package io.tolgee.service.translation

import io.tolgee.activity.PublicParamsProvider
import io.tolgee.activity.data.DescribingDataMap
import io.tolgee.activity.data.PropertyModifications
import io.tolgee.activity.projectActivity.BranchScope
import io.tolgee.model.translation.TranslationComment
import io.tolgee.service.security.UserAccountService
import jakarta.persistence.EntityManager
import org.springframework.stereotype.Component

@Component
class CommentActivityParamsProvider(
  private val entityManager: EntityManager,
  private val userAccountService: UserAccountService,
) : PublicParamsProvider {
  override fun provide(
    revisionIds: List<Long>,
    branchScope: BranchScope,
    viewLanguageIds: Set<Long>?,
  ): Map<Long, Any?> =
    loadCommentTexts(revisionIds)
      .groupBy { it.projectId }
      .flatMap { (projectId, texts) -> mentionedUsersParams(projectId, texts) }
      .toMap()

  private fun loadCommentTexts(revisionIds: List<Long>): List<RevisionCommentTexts> =
    entityManager
      .createQuery(
        """select me.activityRevision.id, me.activityRevision.projectId, me.modifications, me.describingData
        from ActivityModifiedEntity me
        where me.activityRevision.id in :revisionIds and me.entityClass = :entityClass
          and me.activityRevision.projectId is not null""",
        Array<Any?>::class.java,
      ).setParameter("revisionIds", revisionIds)
      .setParameter("entityClass", TranslationComment::class.simpleName)
      .resultList
      .map { row ->
        val text = (row[2] as PropertyModifications?)?.get("text")
        RevisionCommentTexts(
          revisionId = row[0] as Long,
          projectId = row[1] as Long,
          texts = listOf(text?.old, text?.new, (row[3] as DescribingDataMap?)?.get("text")).filterIsInstance<String>(),
        )
      }

  private fun mentionedUsersParams(
    projectId: Long,
    commentTexts: List<RevisionCommentTexts>,
  ): List<Pair<Long, Map<String, List<MentionedUser>>>> {
    val idsByRevision =
      commentTexts
        .groupBy({ it.revisionId }) { revision -> revision.texts.flatMap(CommentMentions::userIds) }
        .mapValues { (_, ids) -> ids.flatten().distinct() }
    val users = userAccountService.findMentionableUsers(projectId, idsByRevision.values.flatten().toSet())
    return idsByRevision
      .mapValues { (_, ids) -> ids.mapNotNull { users[it] }.map { MentionedUser(it.id, it.name) } }
      .filterValues { it.isNotEmpty() }
      .map { (revisionId, mentionedUsers) -> revisionId to mapOf("mentionedUsers" to mentionedUsers) }
  }

  private class RevisionCommentTexts(
    val revisionId: Long,
    val projectId: Long,
    val texts: List<String>,
  )

  data class MentionedUser(
    val id: Long,
    val name: String,
  )
}
