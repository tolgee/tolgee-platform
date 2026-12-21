package io.tolgee.development.testDataBuilder.data

import io.tolgee.model.Invitation
import io.tolgee.model.UserAccount
import io.tolgee.model.enums.Scope

class InvitationListCodeFieldTestData : BaseTestData("organization-owner@invitations.com", "Invitations project") {
  val organizationOwner get() = user
  val organization get() = project.organizationOwner
  var membersViewer: UserAccount
  var supporter: UserAccount
  var serverAdmin: UserAccount
  var projectInvitation: Invitation
  var agencyInvitation: Invitation
  var organizationInvitation: Invitation

  init {
    root.apply {
      membersViewer = addUserAccount { username = "members-viewer@invitations.com" }.self
      supporter =
        addUserAccount {
          username = "supporter@invitations.com"
          role = UserAccount.Role.SUPPORTER
        }.self
      serverAdmin =
        addUserAccount {
          username = "server-admin@invitations.com"
          role = UserAccount.Role.ADMIN
        }.self

      projectBuilder.apply {
        addPermission {
          user = membersViewer
          scopes = arrayOf(Scope.MEMBERS_VIEW)
        }
        projectInvitation = inviteUser().self
        agencyInvitation =
          inviteTranslationAgency {
            name = "Agency"
            email = "agency@invitations.com"
          }.self
      }
      organizationInvitation = userAccountBuilder.defaultOrganizationBuilder.inviteUser().self
    }
  }
}
