package io.tolgee.unit

import io.tolgee.model.enums.ProjectPermissionType
import io.tolgee.model.enums.Scope
import io.tolgee.testing.assert
import org.junit.jupiter.api.Test

class PromptsEditScopeTest {
  @Test
  fun `prompts edit grants only what the playground reads`() {
    Scope
      .expand(Scope.PROMPTS_EDIT)
      .assert
      .containsExactlyInAnyOrder(
        Scope.PROMPTS_EDIT,
        Scope.PROMPTS_VIEW,
        Scope.TRANSLATIONS_VIEW,
        Scope.SCREENSHOTS_VIEW,
        Scope.KEYS_VIEW,
      )
  }

  @Test
  fun `only the Manage role can edit the project and its languages`() {
    listOf(Scope.PROJECT_EDIT, Scope.LANGUAGES_EDIT).forEach { scope ->
      ProjectPermissionType.findByScope(scope).assert.containsExactly(ProjectPermissionType.MANAGE)
    }
  }
}
