package io.tolgee.unit.notification

import io.tolgee.model.enums.qa.QaCheckType
import io.tolgee.model.notifications.NotificationType
import io.tolgee.service.notification.work.WorkNotificationLink
import io.tolgee.testing.assert
import org.junit.jupiter.api.Test
import java.net.URLDecoder
import java.util.Date

class WorkNotificationLinkTest {
  @Test
  fun `translations to check opens the filters of its reasons, base language included`() {
    val link =
      WorkNotificationLink.of(
        NotificationType.TRANSLATIONS_TO_CHECK,
        7,
        99,
        listOf("en", "de"),
        setOf("OUTDATED", "QA_ISSUE"),
      )

    val qaTypes = QaCheckType.entries.joinToString(",") { "\"$it\"" }
    decode(link).assert.isEqualTo(
      "/projects/7/translations?languages=en&languages=de&filters=" +
        "{\"filterTranslationState\":[\"OUTDATED\"],\"filterQaCheckTypes\":[$qaTypes]}",
    )
  }

  @Test
  fun `not reviewed and low score use state and AI review filters`() {
    val link =
      WorkNotificationLink.of(
        NotificationType.TRANSLATIONS_TO_CHECK,
        7,
        99,
        listOf("de"),
        setOf("NOT_REVIEWED", "LOW_SCORE"),
      )

    decode(link).assert.isEqualTo(
      "/projects/7/translations?languages=de&filters=" +
        "{\"filterTranslationState\":[\"TRANSLATED\"]," +
        "\"filterAiReviewOutcomes\":[\"BELOW_THRESHOLD\",\"SCORE_ONLY_FAIL\"]}",
    )
  }

  @Test
  fun `suggestions open keys with suggestions`() {
    val link = WorkNotificationLink.of(NotificationType.SUGGESTIONS, 7, 99, listOf("de"), emptySet())

    decode(link).assert.isEqualTo("/projects/7/translations?languages=de&filters={\"filterHasSuggestions\":true}")
  }

  @Test
  fun `new keys open the keys of the notification`() {
    val link = WorkNotificationLink.of(NotificationType.NEW_KEYS, 7, 99, listOf("de"), emptySet())

    decode(link).assert.isEqualTo("/projects/7/translations?languages=de&notification=99")
  }

  @Test
  fun `summary new keys open the keys of the summary window`() {
    val link =
      WorkNotificationLink.ofSummary(NotificationType.NEW_KEYS, 7, listOf("de"), emptySet(), Date(1000), Date(5000))

    decode(link).assert.isEqualTo("/projects/7/translations?languages=de&summaryFrom=1000&summaryTo=5000")
  }

  @Test
  fun `summary translations to check open the same filters as the bell`() {
    val reasons = setOf("OUTDATED")
    WorkNotificationLink
      .ofSummary(NotificationType.TRANSLATIONS_TO_CHECK, 7, listOf("de"), reasons, Date(1000), Date(5000))
      .assert
      .isEqualTo(WorkNotificationLink.of(NotificationType.TRANSLATIONS_TO_CHECK, 7, 99, listOf("de"), reasons))
  }

  private fun decode(link: String) = URLDecoder.decode(link, Charsets.UTF_8)
}
