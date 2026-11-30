package io.tolgee.development.testDataBuilder.data

import io.tolgee.model.UserAccount

class PasskeysTestData : BaseTestData("passkeys_user", "Passkeys project") {
  companion object {
    const val PASSWORD = "admin"
    const val TOTP_USERNAME = "passkeys_totp_user"
    val TOTP_KEY = "meowmeowmeowmeow".toByteArray()
  }

  lateinit var otherUser: UserAccount
  lateinit var totpUser: UserAccount

  init {
    root.apply {
      addUserAccount {
        username = "passkeys_other_user"
        name = "Other"
        otherUser = this
      }
      addUserAccount {
        username = TOTP_USERNAME
        name = "Totp"
        totpKey = TOTP_KEY
        totpUser = this
      }
    }
  }
}
