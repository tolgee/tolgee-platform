package io.tolgee.development.testDataBuilder.data

import io.tolgee.development.testDataBuilder.builders.TestDataBuilder
import io.tolgee.model.Organization
import io.tolgee.model.Project
import io.tolgee.model.UserAccount
import io.tolgee.model.enums.OrganizationRoleType
import io.tolgee.model.enums.ProjectPermissionType

class ProjectTransferringTestData(
  roleInAnotherOrganization: OrganizationRoleType = OrganizationRoleType.OWNER,
) {
  lateinit var user2: UserAccount
  lateinit var user: UserAccount
  lateinit var editor: UserAccount
  lateinit var organization: Organization
  lateinit var notOwnedOrganization: Organization
  lateinit var anotherOrganization: Organization

  lateinit var project: Project

  val root = TestDataBuilder()

  init {
    root.apply {
      addUserAccount {
        username = "pepik"
        name = "Josef Kajetan"
        user2 = this
      }
      addUserAccount {
        username = "test_username"
        name = "Filip Malecek"
        user = this
      }
      addUserAccount {
        username = "project_transferring_editor"
        name = "Edit Member"
        editor = this
      }

      addOrganization {
        name = "Not owned organization"
        notOwnedOrganization = this
      }

      addOrganization {
        name = "Another organization"
        anotherOrganization = this
      }.build {
        addRole {
          user = this@ProjectTransferringTestData.user
          type = roleInAnotherOrganization
        }
        addRole {
          user = this@ProjectTransferringTestData.editor
          type = OrganizationRoleType.OWNER
        }
      }

      addOrganization {
        name = "Owned organization"
        organization = this
      }.build organizationBuilder@{
        addRole {
          type = OrganizationRoleType.OWNER
          user = this@ProjectTransferringTestData.user
        }
        addProject(organizationOwner = this@organizationBuilder.self) {
          name = "Organization owned project"
          organizationOwner = this@organizationBuilder.self
          project = this
        }.build {
          addPermission {
            user = this@ProjectTransferringTestData.user2
            type = ProjectPermissionType.VIEW
          }
          addPermission {
            user = this@ProjectTransferringTestData.editor
            type = ProjectPermissionType.EDIT
          }
        }
      }
    }
  }
}
