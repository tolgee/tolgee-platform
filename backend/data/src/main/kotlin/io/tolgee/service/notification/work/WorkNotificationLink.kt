package io.tolgee.service.notification.work

import io.tolgee.dtos.cacheable.LanguageDto
import io.tolgee.model.notifications.NotificationType
import tools.jackson.databind.json.JsonMapper
import java.net.URLEncoder
import java.util.Date

/** `filters` is `FiltersInternal` of the webapp's TranslationFilters/tools.ts: a renamed field there drops from old links. */
object WorkNotificationLink {
  private val jsonMapper = JsonMapper.builder().build()

  fun of(
    projectId: Long,
    notificationId: Long,
    languageTags: List<String>,
  ): String = build(projectId, languageTags, listOf("notification" to notificationId.toString()))

  fun ofSummary(
    type: NotificationType,
    projectId: Long,
    languageTags: List<String>,
    since: Date,
    until: Date,
  ): String {
    if (type == NotificationType.COMMENT_ADDED) {
      return build(projectId, languageTags, listOf("filters" to jsonMapper.writeValueAsString(HAS_COMMENTS)))
    }
    require(type in NotificationType.WORK_TYPES) { "$type is not a work notification type" }
    return build(
      projectId,
      languageTags,
      listOf(
        "summaryFrom" to since.time.toString(),
        "summaryTo" to until.time.toString(),
        "summaryType" to type.name,
      ),
    )
  }

  /** The base language first, so people see the source text next to their languages. */
  fun languageTags(
    projectLanguages: List<LanguageDto>,
    languageIds: Collection<Long>,
  ): List<String> =
    projectLanguages
      .filter { it.base || it.id in languageIds }
      .sortedByDescending { it.base }
      .map { it.tag }

  private fun build(
    projectId: Long,
    languageTags: List<String>,
    params: List<Pair<String, String>>,
  ): String {
    val query =
      (languageTags.map { "languages" to it } + params)
        .joinToString("&") { (name, value) -> "$name=${URLEncoder.encode(value, Charsets.UTF_8)}" }
    return "/projects/$projectId/translations?$query"
  }

  private val HAS_COMMENTS = mapOf("filterHasComments" to true)
}
