package io.tolgee.unit.notification

import io.tolgee.dtos.cacheable.LanguageDto
import io.tolgee.model.notifications.NotificationType
import io.tolgee.service.notification.work.WorkNotificationLink
import io.tolgee.testing.assert
import org.junit.jupiter.api.Test
import java.net.URLDecoder
import java.util.Date

class WorkNotificationLinkTest {
  @Test
  fun `a bell link opens the keys of the notification`() {
    val link = WorkNotificationLink.of(7, 99, listOf("en", "de"))

    decode(link).assert.isEqualTo("/projects/7/translations?languages=en&languages=de&notification=99")
  }

  @Test
  fun `a summary link opens the keys of its type in the summary window`() {
    val link = WorkNotificationLink.ofSummary(NotificationType.SUGGESTIONS, 7, listOf("de"), Date(1000), Date(5000))

    decode(link).assert.isEqualTo(
      "/projects/7/translations?languages=de&summaryFrom=1000&summaryTo=5000&summaryType=SUGGESTIONS",
    )
  }

  @Test
  fun `a summary comments link opens translations with comments`() {
    val link = WorkNotificationLink.ofSummary(NotificationType.COMMENT_ADDED, 7, listOf("de"), Date(1000), Date(5000))

    decode(link).assert.isEqualTo("/projects/7/translations?languages=de&filters={\"filterHasComments\":true}")
  }

  @Test
  fun `language tags start with the base language, also when the person has no access to it`() {
    val languages =
      listOf(
        LanguageDto(id = 1, tag = "de", name = "German"),
        LanguageDto(id = 2, tag = "en", name = "English", base = true),
        LanguageDto(id = 3, tag = "fr", name = "French"),
      )

    WorkNotificationLink.languageTags(languages, setOf(1L)).assert.containsExactly("en", "de")
  }

  private fun decode(link: String) = URLDecoder.decode(link, Charsets.UTF_8)
}
