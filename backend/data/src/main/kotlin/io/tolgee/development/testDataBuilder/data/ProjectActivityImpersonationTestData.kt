package io.tolgee.development.testDataBuilder.data

import io.tolgee.model.UserAccount

class ProjectActivityImpersonationTestData : BaseTestData() {
  val admin: UserAccount =
    root
      .addUserAccount {
        username = "activity_impersonating_admin"
        name = "Impersonating Admin"
        role = UserAccount.Role.ADMIN
      }.self
}
