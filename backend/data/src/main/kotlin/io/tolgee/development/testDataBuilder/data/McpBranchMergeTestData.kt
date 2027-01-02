package io.tolgee.development.testDataBuilder.data

import io.tolgee.model.ApiKey
import io.tolgee.model.enums.Scope

class McpBranchMergeTestData : BaseTestData("mcp_branch_merge_user", "mcp_branch_merge_project") {
  lateinit var pakWithoutBranchManagement: ApiKey
  lateinit var pakViewingOnlyEnglish: ApiKey

  private val viewerScopes = setOf(Scope.BRANCH_MANAGEMENT, Scope.KEYS_VIEW, Scope.TRANSLATIONS_VIEW)

  init {
    val viewer = root.addUserAccount { username = "english_viewer" }.self
    projectBuilder.apply {
      self.useBranching = true

      addPermission {
        project = projectBuilder.self
        user = viewer
        type = null
        scopes = viewerScopes.toTypedArray()
        viewLanguages = mutableSetOf(englishLanguage)
      }

      addApiKey {
        key = "mcp_branch_merge_without_branch_management_pak"
        scopesEnum = (Scope.projectAssignable - setOf(Scope.BRANCH_MANAGEMENT, Scope.ADMIN)).toMutableSet()
        userAccount = userAccountBuilder.self
        pakWithoutBranchManagement = this
      }
      addApiKey {
        key = "mcp_branch_merge_english_viewer_pak"
        scopesEnum = viewerScopes.toMutableSet()
        userAccount = viewer
        pakViewingOnlyEnglish = this
      }
    }
  }
}
