package io.tolgee.service.translation

/** A mention is stored in the comment text as `@[user:123]`. The webapp writes and renders the same format. */
object CommentMentions {
  private val TOKEN = Regex("""@\[user:(\d+)]""")

  fun userIds(text: String): Set<Long> = TOKEN.findAll(text).mapNotNull { it.groupValues[1].toLongOrNull() }.toSet()

  /** People in the thread of a comment: mentioned in it, or who wrote or were mentioned in an earlier one. */
  fun threadUserIds(
    text: String,
    earlier: List<Pair<Long?, String>>,
  ): Set<Long> =
    userIds(text) + earlier.flatMap { (authorId, earlierText) -> userIds(earlierText) + listOfNotNull(authorId) }

  fun token(userId: Long) = "@[user:$userId]"

  fun replace(
    text: String,
    name: (Long) -> String,
  ): String = TOKEN.replace(text) { match -> match.groupValues[1].toLongOrNull()?.let(name) ?: match.value }
}
