package io.tolgee.unit

import io.tolgee.model.enums.Scope
import io.tolgee.testing.assert
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

class GitIntegrationScopesTest {
  @Test
  fun `managing Git repositories includes pushing`() {
    Scope.expand(Scope.GIT_MANAGE).assert.contains(Scope.GIT_MANAGE, Scope.GIT_PUSH)
  }

  @Test
  fun `pushing does not include managing`() {
    assertThat(Scope.expand(Scope.GIT_PUSH)).doesNotContain(Scope.GIT_MANAGE)
  }

  @Test
  fun `a project admin has both Git scopes`() {
    Scope.expand(Scope.ADMIN).assert.contains(Scope.GIT_MANAGE, Scope.GIT_PUSH)
  }
}
