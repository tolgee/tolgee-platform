package io.tolgee.development.testDataBuilder.data

import io.tolgee.model.UserAccount
import io.tolgee.model.enums.OrganizationRoleType
import io.tolgee.model.enums.ProjectPermissionType
import io.tolgee.model.enums.ThirdPartyAuthType

class PasskeysTestData : BaseTestData("passkeys_user", "Passkeys project") {
  companion object {
    const val PASSWORD = "admin"
    const val TOTP_USERNAME = "passkeys_totp_user"
    val TOTP_KEY = "meowmeowmeowmeow".toByteArray()
    const val RECOVERY_CODE = "aaaa-bbbb-cccc-dddd"
    const val UNVERIFIED_USERNAME = "passkeys_unverified_user"
    const val RESET_USERNAME = "passkeys-reset@tolgee.test"
  }

  lateinit var otherUser: UserAccount
  lateinit var totpUser: UserAccount
  lateinit var managedUser: UserAccount
  lateinit var thirdPartyUser: UserAccount
  lateinit var memberUser: UserAccount
  lateinit var adminUser: UserAccount

  init {
    root.apply {
      val otherUserBuilder =
        addUserAccount {
          username = "passkeys_other_user"
          name = "Other"
          otherUser = this
        }
      addUserAccount {
        username = "passkeys_member_user"
        name = "Member"
        memberUser = this
      }
      otherUserBuilder.defaultOrganizationBuilder.build {
        addRole {
          user = memberUser
          type = OrganizationRoleType.MEMBER
        }
      }
      addProject {
        name = "Other's project"
        organizationOwner = otherUserBuilder.defaultOrganizationBuilder.self
      }.build {
        addPermission {
          user = memberUser
          type = ProjectPermissionType.TRANSLATE
        }
      }
      addUserAccount {
        username = "passkeys_admin_user"
        name = "Admin"
        role = UserAccount.Role.ADMIN
        adminUser = this
      }
      addUserAccount {
        username = TOTP_USERNAME
        name = "Totp"
        totpKey = TOTP_KEY
        mfaRecoveryCodes = listOf(RECOVERY_CODE)
        totpUser = this
      }
      addUserAccount {
        username = UNVERIFIED_USERNAME
        name = "Unverified"
      }.setEmailVerification {}
      addUserAccount {
        username = RESET_USERNAME
        name = "Reset"
      }
      addUserAccount {
        username = "passkeys_managed_user"
        name = "Managed"
        accountType = UserAccount.AccountType.MANAGED
        managedUser = this
      }
      addUserAccount {
        username = "passkeys_third_party_user"
        name = "Third party"
        thirdPartyAuthType = ThirdPartyAuthType.GITHUB
        thirdPartyAuthId = "passkeys-github-id"
        accountType = UserAccount.AccountType.THIRD_PARTY
        thirdPartyUser = this
      }.rawPassword = null
    }
  }
}
