package io.tolgee.service.notification.comment

import io.tolgee.model.translation.TranslationComment
import java.net.URLEncoder

/** `comments` is read by the webapp's `KeyEditForm`. */
object CommentNotificationLink {
  fun of(comment: TranslationComment): String {
    val key = comment.translation.key
    return of(
      projectId = key.project.id,
      keyId = key.id,
      branchName = key.branch?.takeIf { !it.isDefault }?.name,
      languageTag = comment.translation.language.tag,
    )
  }

  fun of(
    projectId: Long,
    keyId: Long,
    branchName: String?,
    languageTag: String,
  ): String {
    val tag = encode(languageTag)
    val branch = branchName?.let { "/tree/${encode(it)}" }.orEmpty()
    return "/projects/$projectId/translations/single$branch?id=$keyId&languages=$tag&comments=$tag"
  }

  private fun encode(value: String) = URLEncoder.encode(value, Charsets.UTF_8).replace("+", "%20")
}
