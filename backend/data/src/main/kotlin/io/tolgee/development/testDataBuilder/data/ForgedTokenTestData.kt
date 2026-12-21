package io.tolgee.development.testDataBuilder.data

import io.tolgee.model.UserAccount

class ForgedTokenTestData : BaseTestData() {
  val attacker: UserAccount = root.addUserAccount { username = "forger@tolgee.io" }.self
  val admin: UserAccount =
    root
      .addUserAccount {
        username = "forged-admin@tolgee.io"
        role = UserAccount.Role.ADMIN
      }.self
}
