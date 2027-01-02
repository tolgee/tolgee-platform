package io.tolgee.service.translation

/** A mention is stored in the comment text as `@[user:123]`. The webapp writes and renders the same format. */
object CommentMentions {
  private val TOKEN = Regex("""@\[user:(\d+)]""")

  fun userIds(text: String): Set<Long> = TOKEN.findAll(text).mapNotNull { it.groupValues[1].toLongOrNull() }.toSet()

  /** People in the thread of a comment: mentioned in it, or who wrote or were mentioned in an earlier one. */
  fun threadUserIds(
    text: String,
    earlier: List<Pair<Long?, String>>,
    mentionable: (Set<Long>) -> Set<Long> = { it },
  ): Set<Long> {
    val mentioned = userIds(text) + earlier.flatMap { (_, earlierText) -> userIds(earlierText) }
    return mentionable(mentioned) + earlier.mapNotNull { (authorId, _) -> authorId }
  }

  fun keepOnly(
    text: String,
    allowedUserIds: Set<Long>,
  ): String {
    var current = text
    while (true) {
      val filtered = replace(current) { id -> token(id).takeIf { id in allowedUserIds }.orEmpty() }
      if (filtered == current) return filtered
      current = filtered
    }
  }

  fun token(userId: Long) = "@[user:$userId]"

  fun replace(
    text: String,
    replacement: (Long) -> String,
  ): String = TOKEN.replace(text) { match -> match.groupValues[1].toLongOrNull()?.let(replacement) ?: match.value }
}
