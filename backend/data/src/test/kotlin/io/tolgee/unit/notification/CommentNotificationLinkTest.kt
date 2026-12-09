package io.tolgee.unit.notification

import io.tolgee.service.notification.comment.CommentNotificationLink
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

class CommentNotificationLinkTest {
  @Test
  fun `a key in the default branch opens its single view`() {
    assertThat(CommentNotificationLink.of(1, 2, null, "de-AT"))
      .isEqualTo("/projects/1/translations/single?id=2&languages=de-AT&comments=de-AT")
  }

  @Test
  fun `a key in another branch opens that branch, with the name encoded`() {
    assertThat(CommentNotificationLink.of(1, 2, "feature/new checkout", "de"))
      .isEqualTo("/projects/1/translations/single/tree/feature%2Fnew%20checkout?id=2&languages=de&comments=de")
  }
}
