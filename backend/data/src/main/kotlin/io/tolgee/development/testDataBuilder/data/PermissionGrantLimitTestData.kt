package io.tolgee.development.testDataBuilder.data

import io.tolgee.model.Invitation
import io.tolgee.model.Language
import io.tolgee.model.UserAccount
import io.tolgee.model.enums.OrganizationRoleType
import io.tolgee.model.enums.ProjectPermissionType
import io.tolgee.model.enums.Scope

class PermissionGrantLimitTestData : BaseTestData("owner@grant-limit.com", "Grant limit project") {
  var german: Language
  var membersEditor: UserAccount
  var viewingMembersEditor: UserAccount
  var englishMembersEditor: UserAccount
  var englishReviewer: UserAccount
  var target: UserAccount
  var manageInvitation: Invitation
  var viewInvitation: Invitation
  var germanInvitation: Invitation

  init {
    root.apply {
      membersEditor = addUserAccount { username = "members-editor@grant-limit.com" }.self
      viewingMembersEditor = addUserAccount { username = "viewing-members-editor@grant-limit.com" }.self
      englishMembersEditor = addUserAccount { username = "english-members-editor@grant-limit.com" }.self
      englishReviewer = addUserAccount { username = "english-reviewer@grant-limit.com" }.self
      target = addUserAccount { username = "target@grant-limit.com" }.self

      userAccountBuilder.defaultOrganizationBuilder.build {
        self.basePermission.type = ProjectPermissionType.MANAGE
        addRole {
          user = target
          type = OrganizationRoleType.MEMBER
        }
      }

      projectBuilder.apply {
        german = addGerman().self
        addPermission {
          user = membersEditor
          scopes = arrayOf(Scope.MEMBERS_EDIT)
        }
        addPermission {
          user = viewingMembersEditor
          scopes = ProjectPermissionType.VIEW.availableScopes + Scope.MEMBERS_EDIT
        }
        addPermission {
          user = englishMembersEditor
          scopes = ProjectPermissionType.TRANSLATE.availableScopes + Scope.MEMBERS_EDIT
          viewLanguages = mutableSetOf(englishLanguage)
          translateLanguages = mutableSetOf(englishLanguage)
        }
        addPermission {
          user = englishReviewer
          scopes =
            ProjectPermissionType.REVIEW.availableScopes + Scope.TRANSLATION_SUGGESTIONS_MANAGE + Scope.MEMBERS_EDIT
          translateLanguages = mutableSetOf(englishLanguage)
          stateChangeLanguages = mutableSetOf(englishLanguage)
          suggestLanguages = mutableSetOf(englishLanguage)
          suggestManageLanguages = mutableSetOf(englishLanguage)
        }
        addPermission {
          user = target
          type = ProjectPermissionType.VIEW
        }
        manageInvitation = inviteUser { self.type = ProjectPermissionType.MANAGE }.self
        viewInvitation = inviteUser { self.type = ProjectPermissionType.VIEW }.self
        germanInvitation =
          inviteUser {
            self.type = ProjectPermissionType.TRANSLATE
            self.translateLanguages = mutableSetOf(german)
            self.suggestLanguages = mutableSetOf(englishLanguage)
          }.self
      }
    }
  }
}
