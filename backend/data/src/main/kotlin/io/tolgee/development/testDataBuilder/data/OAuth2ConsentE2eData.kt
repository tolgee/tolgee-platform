package io.tolgee.development.testDataBuilder.data

import io.tolgee.model.enums.OrganizationRoleType

/**
 * A user with two projects in their own organization and a plain membership in a second organization, plus a user
 * who has only their own organization, for driving the OAuth2 consent screen in the browser.
 *
 * The OAuth client itself is not test data — it comes from `tolgee.oauth2.*` configuration.
 */
class OAuth2ConsentE2eData : BaseTestData(USERNAME, "OAuth2 Consent Project") {
  init {
    userAccountBuilder.setUserPreferences {
      preferredOrganization = userAccountBuilder.defaultOrganizationBuilder.self
    }

    root.addProject {
      name = "OAuth2 Consent Second Project"
      organizationOwner = projectBuilder.self.organizationOwner
    }

    val memberOrganization =
      root
        .addOrganization { name = MEMBER_ORGANIZATION_NAME }
        .build {
          addRole {
            user = this@OAuth2ConsentE2eData.user
            type = OrganizationRoleType.MEMBER
          }
        }.self

    root.addProject {
      name = "OAuth2 Consent Member Project"
      organizationOwner = memberOrganization
    }

    root.addUserAccount { username = SINGLE_ORGANIZATION_USERNAME }
  }

  companion object {
    const val USERNAME = "oauth2ConsentUser"
    const val SINGLE_ORGANIZATION_USERNAME = "oauth2ConsentSingleOrganizationUser"
    const val MEMBER_ORGANIZATION_NAME = "OAuth2 Consent Member Organization"
  }
}
