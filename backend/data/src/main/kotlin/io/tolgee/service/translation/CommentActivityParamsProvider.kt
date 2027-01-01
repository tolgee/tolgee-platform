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
  ): Map<Long, Any?> {
    val rows =
      entityManager
        .createQuery(
          """select me.activityRevision.id, me.modifications, me.describingData, p.id, p.public
          from ActivityModifiedEntity me join Project p on p.id = me.activityRevision.projectId
          where me.activityRevision.id in :revisionIds and me.entityClass = :entityClass""",
          Array<Any?>::class.java,
        ).setParameter("revisionIds", revisionIds)
        .setParameter("entityClass", TranslationComment::class.simpleName)
        .resultList

    return rows
      .groupBy { it[3] as Long to it[4] as Boolean }
      .flatMap { (project, projectRows) -> mentionedUsersByRevision(project.first, project.second, projectRows) }
      .toMap()
  }

  private fun mentionedUsersByRevision(
    projectId: Long,
    projectIsPublic: Boolean,
    rows: List<Array<Any?>>,
  ): List<Pair<Long, Map<String, List<MentionedUser>>>> {
    val textsByRevision =
      rows
        .groupBy({ it[0] as Long }) { row ->
          val text = (row[1] as PropertyModifications?)?.get("text")
          listOf(text?.old, text?.new, (row[2] as DescribingDataMap?)?.get("text")).filterIsInstance<String>()
        }.mapValues { (_, texts) -> texts.flatten().joinToString("\n") }
    val users =
      userAccountService.findMentionedUsers(projectId, projectIsPublic, textsByRevision.values.joinToString("\n"))
    return textsByRevision
      .mapValues { (_, text) ->
        CommentMentions.userIds(text).mapNotNull { users[it] }.map { MentionedUser(it.id, it.name) }
      }.filterValues { it.isNotEmpty() }
      .map { (revisionId, mentionedUsers) -> revisionId to mapOf("mentionedUsers" to mentionedUsers) }
  }

  data class MentionedUser(
    val id: Long,
    val name: String,
  )
}
