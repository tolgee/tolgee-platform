package io.tolgee.development.testDataBuilder.data

import io.tolgee.model.enums.ProjectPermissionType

class GoToProjectE2eData : BaseTestData(SINGLE_PROJECT_USER, SINGLE_PROJECT_NAME) {
  init {
    root.apply {
      userAccountBuilder.defaultOrganizationBuilder.self.name = SINGLE_PROJECT_ORGANIZATION

      addUserAccount {
        username = NO_PROJECT_USER
      }

      val manyProjectsUser =
        addUserAccount {
          username = MANY_PROJECTS_USER
          name = MANY_PROJECTS_ORGANIZATION
        }

      addProject(manyProjectsUser.defaultOrganizationBuilder.self) {
        name = OWN_PROJECT_NAME
      }

      projectBuilder.addPermission {
        user = manyProjectsUser.self
        type = ProjectPermissionType.MANAGE
      }
    }
  }

  companion object {
    const val SINGLE_PROJECT_USER = "goToProjectSingle"
    const val SINGLE_PROJECT_NAME = "Single Project"
    const val SINGLE_PROJECT_ORGANIZATION = "Acme"
    const val NO_PROJECT_USER = "goToProjectNone"
    const val MANY_PROJECTS_USER = "goToProjectMany"
    const val MANY_PROJECTS_ORGANIZATION = "Globex"
    const val OWN_PROJECT_NAME = "Own Project"
  }
}
