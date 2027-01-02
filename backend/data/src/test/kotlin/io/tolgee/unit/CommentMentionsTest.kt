package io.tolgee.unit

import io.tolgee.service.translation.CommentMentions
import io.tolgee.testing.assert
import org.junit.jupiter.api.Test

class CommentMentionsTest {
  @Test
  fun `removes tokens nested several times`() {
    CommentMentions.keepOnly("@[us@[use@[user:0]r:0]er:5]", emptySet()).assert.isEqualTo("")
  }

  @Test
  fun `removes a token that forms next to an allowed one`() {
    CommentMentions.keepOnly("@[user:@[user:0]5] @[user:1]", setOf(1)).assert.isEqualTo(" @[user:1]")
  }

  @Test
  fun `keeps an allowed token written inside another one`() {
    CommentMentions.keepOnly("@[use@[user:1]r:5]", setOf(1)).assert.isEqualTo("@[use@[user:1]r:5]")
  }

  @Test
  fun `an earlier author stays in the thread when nobody can be mentioned`() {
    CommentMentions
      .threadUserIds("@[user:1]", listOf(2L to "@[user:3]")) { emptySet() }
      .assert
      .isEqualTo(setOf(2L))
  }
}
