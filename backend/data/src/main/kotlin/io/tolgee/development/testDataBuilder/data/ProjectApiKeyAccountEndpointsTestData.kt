package io.tolgee.development.testDataBuilder.data

import io.tolgee.model.ApiKey
import io.tolgee.model.Pat
import io.tolgee.model.enums.Scope

class ProjectApiKeyAccountEndpointsTestData : BaseTestData() {
  lateinit var pat: Pat
  lateinit var apiKey: ApiKey

  init {
    userAccountBuilder.addPat {
      description = "account endpoints"
      pat = this
    }

    projectBuilder.addApiKey {
      key = "test_api_key_account_endpoints"
      scopesEnum = mutableSetOf(Scope.TRANSLATIONS_VIEW)
      userAccount = user
      apiKey = this
    }
  }
}
