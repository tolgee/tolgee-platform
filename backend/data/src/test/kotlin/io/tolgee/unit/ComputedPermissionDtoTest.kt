package io.tolgee.unit

import io.tolgee.dtos.ComputedPermissionDto
import io.tolgee.model.Permission
import io.tolgee.model.enums.Scope
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

class ComputedPermissionDtoTest {
  @Test
  fun `no permission does not mean unrestricted languages`() {
    assertThat(ComputedPermissionDto.NONE.viewLanguageRestriction).isEmpty()
    assertThat(ComputedPermissionDto.COMMUNITY.viewLanguageRestriction).isNull()
  }

  @Test
  fun `without translations view no language can be viewed`() {
    val permission = Permission(type = null).apply { scopes = arrayOf(Scope.ACTIVITY_VIEW) }

    assertThat(ComputedPermissionDto(permission).viewLanguageRestriction).isEmpty()
  }
}
