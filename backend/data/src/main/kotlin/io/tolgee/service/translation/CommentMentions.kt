package io.tolgee.service.translation

/** A mention is stored in the comment text as `@[user:123]`. The webapp writes and renders the same format. */
object CommentMentions {
  private val TOKEN = Regex("""@\[user:(\d+)]""")

  fun userIds(text: String): Set<Long> = TOKEN.findAll(text).mapNotNull { it.groupValues[1].toLongOrNull() }.toSet()
}
