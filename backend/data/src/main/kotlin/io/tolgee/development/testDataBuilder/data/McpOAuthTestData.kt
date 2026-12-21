package io.tolgee.development.testDataBuilder.data

import io.tolgee.model.Organization
import io.tolgee.model.Project
import io.tolgee.model.UserAccount
import io.tolgee.model.enums.OrganizationRoleType
import io.tolgee.model.enums.ProjectPermissionType

/**
 * The MCP resource's project plus [otherProject], a second project the same user manages, so a token bound to one of
 * them can be shown not to reach the other, [memberOrganization], where the user is only a member, and [admin], a
 * server admin who is a member of no organization here.
 */
class McpOAuthTestData : BaseTestData(userName = "mcp_oauth_user", projectName = "mcp_oauth_project") {
  lateinit var otherProject: Project
  lateinit var memberOrganization: Organization
  lateinit var admin: UserAccount

  init {
    admin =
      root
        .addUserAccount {
          username = "mcp_oauth_admin"
          role = UserAccount.Role.ADMIN
        }.self

    memberOrganization =
      root
        .addOrganization { name = "mcp_oauth_member_organization" }
        .build {
          addRole {
            user = this@McpOAuthTestData.user
            type = OrganizationRoleType.MEMBER
          }
        }.self

    otherProject =
      root
        .addProject {
          name = "mcp_oauth_other_project"
          organizationOwner = projectBuilder.self.organizationOwner
        }.build {
          addPermission {
            user = this@McpOAuthTestData.user
            type = ProjectPermissionType.MANAGE
          }
          addLanguage {
            name = "English"
            tag = "en"
          }
        }.self

    projectBuilder.addBranch {
      name = "main"
      isDefault = true
    }
  }
}
