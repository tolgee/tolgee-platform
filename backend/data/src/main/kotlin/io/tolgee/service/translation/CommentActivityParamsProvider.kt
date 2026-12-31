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
    val textsByRevision =
      entityManager
        .createQuery(
          """select me.activityRevision.id, me.modifications, me.describingData from ActivityModifiedEntity me
          where me.activityRevision.id in :revisionIds and me.entityClass = :entityClass""",
          Array<Any?>::class.java,
        ).setParameter("revisionIds", revisionIds)
        .setParameter("entityClass", TranslationComment::class.simpleName)
        .resultList
        .groupBy({ it[0] as Long }) { row ->
          val text = (row[1] as PropertyModifications?)?.get("text")
          listOf(text?.old, text?.new, (row[2] as DescribingDataMap?)?.get("text")).filterIsInstance<String>()
        }.mapValues { (_, texts) -> texts.flatten().joinToString("\n") }

    val users = userAccountService.findMentionedUsers(textsByRevision.values.joinToString("\n"))
    return textsByRevision
      .mapValues { (_, text) ->
        CommentMentions.userIds(text).mapNotNull { users[it] }.map { MentionedUser(it.id, it.name) }
      }.filterValues { it.isNotEmpty() }
      .mapValues { (_, mentionedUsers) -> mapOf("mentionedUsers" to mentionedUsers) }
  }

  data class MentionedUser(
    val id: Long,
    val name: String,
  )
}
