package io.tolgee.api.v2.controllers.v2KeyController

import io.tolgee.ProjectAuthControllerTest
import io.tolgee.development.testDataBuilder.data.LanguagePermissionsTestData
import io.tolgee.fixtures.andAssertThatJson
import io.tolgee.fixtures.andIsForbidden
import io.tolgee.fixtures.andIsForbiddenFor
import io.tolgee.fixtures.andIsOk
import io.tolgee.fixtures.node
import io.tolgee.model.enums.Scope
import io.tolgee.model.enums.TranslationState
import io.tolgee.testing.annotations.ProjectApiKeyAuthTestMethod
import io.tolgee.testing.annotations.ProjectJWTAuthTestMethod
import io.tolgee.testing.assert
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.test.web.servlet.ResultActions
import java.util.Date

@SpringBootTest
@AutoConfigureMockMvc
class KeyControllerLanguagePermissionTest : ProjectAuthControllerTest("/v2/projects/") {
  lateinit var testData: LanguagePermissionsTestData

  @BeforeEach
  fun setup() {
    testData = LanguagePermissionsTestData()
    testDataService.saveTestData(testData.root)
    this.projectSupplier = { testData.project }
  }

  @ProjectJWTAuthTestMethod
  @Test
  fun `denies access for user without the language permission - Token Auth`() {
    userAccount = testData.translateEnOnlyUser
    performUpdate("de").andIsForbidden
  }

  @ProjectJWTAuthTestMethod
  @Test
  fun `allows access for user with language permission - Token Auth`() {
    userAccount = testData.translateEnOnlyUser
    performUpdate("en").andIsOk
  }

  @ProjectJWTAuthTestMethod
  @Test
  fun `allows access for user with all language permissions - Token Auth`() {
    userAccount = testData.translateAllUser
    performUpdate("en").andIsOk
  }

  @ProjectApiKeyAuthTestMethod
  @Test
  fun `denies access for user without the language permission - API key`() {
    userAccount = testData.translateEnOnlyUser
    performUpdate("de").andIsForbidden
  }

  @ProjectApiKeyAuthTestMethod
  @Test
  fun `allows access for user with language permission - API key`() {
    userAccount = testData.translateEnOnlyUser
    performUpdate("en").andIsOk
  }

  @ProjectApiKeyAuthTestMethod
  @Test
  fun `allows access for user with all language permissions - API key`() {
    userAccount = testData.translateAllUser
    performUpdate("en").andIsOk
  }

  @ProjectApiKeyAuthTestMethod(scopes = [Scope.KEYS_EDIT])
  @Test
  fun `response omits translations for an API key without translations view`() {
    userAccount = testData.keysEditTranslateUser
    performUpdate("description" to "changed").andIsOk.andAssertThatJson {
      node("description").isEqualTo("changed")
      node("translations").isObject.isEmpty()
    }
  }

  @ProjectJWTAuthTestMethod
  @Test
  fun `response contains only translations in languages the user can view`() {
    userAccount = testData.viewEnOnlyUser
    performUpdate().andIsOk.andAssertThatJson {
      node("translations").isObject.containsOnlyKeys("en")
    }
  }

  @ProjectApiKeyAuthTestMethod(scopes = [Scope.KEYS_EDIT])
  @Test
  fun `does not confirm a guessed translation text without translations view`() {
    userAccount = testData.keysEditTranslateUser
    performUpdate("translations" to mapOf("en" to testData.englishTranslation.text))
      .andIsForbiddenFor(Scope.TRANSLATIONS_VIEW)
  }

  @ProjectJWTAuthTestMethod
  @Test
  fun `does not confirm a guessed translation text in a language the user cannot view`() {
    userAccount = testData.viewEnOnlyUser
    val correctGuessResponse = performForbiddenUpdate("translations" to mapOf("de" to testData.germanTranslation.text))
    val wrongGuessResponse = performForbiddenUpdate("translations" to mapOf("de" to "wrong guess"))
    correctGuessResponse.assert.isEqualTo(wrongGuessResponse)
  }

  @ProjectJWTAuthTestMethod
  @Test
  fun `does not confirm a guessed translation state in a language the user cannot view`() {
    userAccount = testData.viewEnOnlyUser
    val correctGuessResponse = performForbiddenUpdate("states" to mapOf("de" to testData.germanTranslation.state))
    val wrongGuessResponse = performForbiddenUpdate("states" to mapOf("de" to TranslationState.TRANSLATED))
    correctGuessResponse.assert.isEqualTo(wrongGuessResponse)
  }

  @ProjectJWTAuthTestMethod
  @Test
  fun `response omits translations in a language that is being deleted`() {
    softDeleteGerman()
    userAccount = testData.translateAllUser
    performUpdate().andIsOk.andAssertThatJson {
      node("translations").isObject.containsOnlyKeys("en")
    }
  }

  @ProjectJWTAuthTestMethod
  @Test
  fun `keys info returns only translations in languages the user can view`() {
    userAccount = testData.viewEnOnlyUser
    performKeysInfo().andIsOk.andAssertThatJson {
      node("_embedded.keys[0].translations").isObject.containsOnlyKeys("en")
    }
  }

  @ProjectJWTAuthTestMethod
  @Test
  fun `keys info omits translations in a language that is being deleted`() {
    softDeleteGerman()
    userAccount = testData.translateAllUser
    performKeysInfo().andIsOk.andAssertThatJson {
      node("_embedded.keys[0].translations").isObject.containsOnlyKeys("en")
    }
  }

  private fun softDeleteGerman() {
    executeInNewTransaction {
      languageService.getEntity(testData.germanLanguage.id).deletedAt = Date()
    }
  }

  private fun performKeysInfo(): ResultActions =
    performProjectAuthPost(
      "keys/info",
      mapOf(
        "keys" to listOf(mapOf("name" to testData.englishTranslation.key.name)),
        "languageTags" to listOf("en", "de"),
      ),
    )

  private fun performForbiddenUpdate(change: Pair<String, Any?>): String =
    performUpdate(change)
      .andIsForbidden
      .andReturn()
      .response.contentAsString

  fun performUpdate(langTag: String): ResultActions = performUpdate("translations" to mapOf(langTag to langTag))

  private fun performUpdate(vararg changes: Pair<String, Any?>): ResultActions {
    val key = testData.englishTranslation.key
    return performProjectAuthPut("keys/${key.id}/complex-update", mapOf("name" to key.name, *changes))
  }
}
