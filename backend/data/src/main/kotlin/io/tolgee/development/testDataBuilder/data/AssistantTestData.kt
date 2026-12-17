package io.tolgee.development.testDataBuilder.data

import io.tolgee.model.Organization
import io.tolgee.model.Project
import io.tolgee.model.UserAccount
import io.tolgee.model.enums.OrganizationRoleType
import io.tolgee.model.enums.ProjectPermissionType

class AssistantTestData : BaseTestData() {
  lateinit var projectB: Project
  lateinit var viewOnlyProject: Project
  lateinit var noAccessProject: Project
  lateinit var otherUser: UserAccount
  lateinit var otherOrganization: Organization
  lateinit var outsider: UserAccount

  init {
    root.apply {
      projectB =
        addProject {
          name = "project_b"
          organizationOwner = userAccountBuilder.defaultOrganizationBuilder.self
        }.build {
          val english = addEnglish()
          self.baseLanguage = english.self
        }.self

      val otherUserBuilder = addUserAccount { username = "other_user" }
      otherUser = otherUserBuilder.self
      otherOrganization = otherUserBuilder.defaultOrganizationBuilder.self
      userAccountBuilder.defaultOrganizationBuilder.addRole {
        user = otherUser
        type = OrganizationRoleType.MEMBER
      }
      data.projects.single { it.self == projectB }.addPermission {
        project = projectB
        user = otherUser
        type = ProjectPermissionType.VIEW
      }
      addProject {
        name = "public_project"
        organizationOwner = otherOrganization
        public = true
      }.build {
        val english = addEnglish()
        self.baseLanguage = english.self
      }
      noAccessProject =
        addProject {
          name = "no_access_project"
          organizationOwner = otherOrganization
        }.build {
          val english = addEnglish()
          self.baseLanguage = english.self
        }.self
      outsider = addUserAccount { username = "outsider" }.self
      viewOnlyProject =
        addProject {
          name = "view_only_project"
          organizationOwner = otherUserBuilder.defaultOrganizationBuilder.self
        }.build {
          val english = addEnglish()
          self.baseLanguage = english.self
          addPermission {
            project = this@build.self
            user = this@AssistantTestData.user
            type = ProjectPermissionType.VIEW
          }
        }.self
    }

    projectBuilder.build {
      addCzech()
      addKey("existing-key")
      addKey { name = "dog-key" }.build { addTranslation("en", "A good dog") }
      addKey { name = "cat-key" }.build { addTranslation("en", "A lazy cat") }
    }
  }
}
