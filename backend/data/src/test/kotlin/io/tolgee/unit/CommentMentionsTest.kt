package io.tolgee.unit

import io.tolgee.service.translation.CommentMentions
import io.tolgee.testing.assert
import org.junit.jupiter.api.Test

class CommentMentionsTest {
  @Test
  fun `keeps the allowed tokens and removes the others`() {
    CommentMentions.keepOnly("@[user:1] and @[user:2], hi", setOf(1)).assert.isEqualTo("@[user:1] and , hi")
  }

  @Test
  fun `removes a token that forms when a token inside it is removed`() {
    CommentMentions.keepOnly("hi @[use@[user:0]r:5]", emptySet()).assert.isEqualTo("hi ")
  }

  @Test
  fun `removes tokens nested several times`() {
    CommentMentions.keepOnly("@[us@[use@[user:0]r:0]er:5]", emptySet()).assert.isEqualTo("")
  }

  @Test
  fun `removes a token that forms around an allowed one`() {
    CommentMentions.keepOnly("@[user:@[user:0]5] @[user:1]", setOf(1)).assert.isEqualTo(" @[user:1]")
  }
}
