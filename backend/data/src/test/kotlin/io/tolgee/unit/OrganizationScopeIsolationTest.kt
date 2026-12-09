package io.tolgee.unit

import io.tolgee.dtos.ComputedPermissionDto
import io.tolgee.model.UserAccount
import io.tolgee.model.enums.ProjectPermissionType
import io.tolgee.model.enums.Scope
import io.tolgee.testing.assert
import org.junit.jupiter.api.Test

class OrganizationScopeIsolationTest {
  @Test
  fun `no project permission level grants an organization-level scope`() {
    ProjectPermissionType.entries.forEach { type ->
      type.availableScopes.forEach { scope ->
        scope.organizationLevel.assert.isFalse()
      }
    }
  }

  @Test
  fun `no project permission level grants an organization-level scope after expansion`() {
    val grantedByProjectLevels =
      ProjectPermissionType.entries
        .flatMap { Scope.expand(it.availableScopes).toList() }
        .toSet()
    val orgScopes = Scope.entries.filter { it.organizationLevel }.toSet()
    grantedByProjectLevels.intersect(orgScopes).assert.isEmpty()
  }

  @Test
  fun `a server admin holding full project access is not treated as using the admin override`() {
    val ownAccess = ComputedPermissionDto.ORGANIZATION_OWNER
    ownAccess.getAdminOrSupporterPermissions(UserAccount.Role.ADMIN).assert.isSameAs(ownAccess)
  }
}
