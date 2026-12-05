package io.tolgee.development.testDataBuilder.data

import io.tolgee.development.testDataBuilder.builders.TestDataBuilder
import io.tolgee.model.Organization
import io.tolgee.model.QuickStart
import io.tolgee.model.UserAccount
import io.tolgee.model.enums.OrganizationRoleType
import io.tolgee.model.enums.ProjectPermissionType
import io.tolgee.model.enums.ThirdPartyAuthType
import jakarta.persistence.EntityManager
import java.time.Duration
import java.util.Date

class PasskeysTestData : BaseTestData("passkeys_user", "Passkeys project") {
  companion object {
    const val PASSWORD = "admin"
    const val TOTP_USERNAME = "passkeys_totp_user"
    val TOTP_KEY = "meowmeowmeowmeow".toByteArray()
    const val RECOVERY_CODE = "aaaa-bbbb-cccc-dddd"
    const val UNVERIFIED_USERNAME = "passkeys_unverified_user"
    const val RESET_USERNAME = "passkeys-reset@tolgee.test"
    const val PROMPT_USERNAME = "passkeys_prompt_user"
    const val PROMPT_TOTP_USERNAME = "passkeys_prompt_totp_user"
    val TOTP_USERNAMES = listOf(TOTP_USERNAME, PROMPT_TOTP_USERNAME)
    const val PROMPT_QUICK_START_USERNAME = "passkeys_prompt_quick_start_user"
    val PROMPT_USERNAMES = listOf(PROMPT_USERNAME, PROMPT_TOTP_USERNAME, PROMPT_QUICK_START_USERNAME)
    private val PROMPT_USER_AGE: Duration = Duration.ofDays(8)

    /** Auditing overwrites createdAt on persist, so the age is set after storing. */
    fun ageStoredPromptUsers(
      entityManager: EntityManager,
      now: Date,
    ) {
      entityManager
        .createNativeQuery("update user_account set created_at = :createdAt where username in (:usernames)")
        .setParameter("createdAt", Date.from(now.toInstant().minus(PROMPT_USER_AGE)))
        .setParameter("usernames", PROMPT_USERNAMES)
        .executeUpdate()
    }

    fun openStoredQuickStartGuide(
      entityManager: EntityManager,
      data: TestDataBuilder,
    ) {
      val user = data.data.userAccounts.single { it.self.username == PROMPT_QUICK_START_USERNAME }
      val quickStart = QuickStart(entityManager.getReference(UserAccount::class.java, user.self.id))
      quickStart.organization =
        entityManager.getReference(Organization::class.java, user.defaultOrganizationBuilder.self.id)
      entityManager.persist(quickStart)
    }
  }

  lateinit var otherUser: UserAccount
  lateinit var totpUser: UserAccount
  lateinit var managedUser: UserAccount
  lateinit var thirdPartyUser: UserAccount
  lateinit var memberUser: UserAccount
  lateinit var adminUser: UserAccount
  lateinit var promptUser: UserAccount
  lateinit var promptTotpUser: UserAccount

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
        username = PROMPT_USERNAME
        name = "Prompt"
        promptUser = this
      }
      addUserAccount {
        username = PROMPT_TOTP_USERNAME
        name = "Prompt totp"
        totpKey = TOTP_KEY
        mfaRecoveryCodes = listOf(RECOVERY_CODE)
        promptTotpUser = this
      }
      addUserAccount {
        username = PROMPT_QUICK_START_USERNAME
        name = "Prompt quick start"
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
