package io.tolgee.api.v2.controllers.translations.v2TranslationsController

import io.tolgee.ProjectAuthControllerTest
import io.tolgee.development.testDataBuilder.data.LanguagePermissionsTestData
import io.tolgee.dtos.request.SuggestRequestDto
import io.tolgee.dtos.request.translation.SetTranslationsWithKeyDto
import io.tolgee.fixtures.andAssertThatJson
import io.tolgee.fixtures.andIsForbidden
import io.tolgee.fixtures.andIsOk
import io.tolgee.testing.annotations.ProjectJWTAuthTestMethod
import io.tolgee.testing.assert
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import java.util.Date

@SpringBootTest
@AutoConfigureMockMvc
class TranslationsControllerLanguagePermissionTest : ProjectAuthControllerTest("/v2/projects/") {
  lateinit var testData: LanguagePermissionsTestData

  @BeforeEach
  fun setup() {
    testData = LanguagePermissionsTestData()
    testData.project.baseLanguage = testData.germanLanguage
    this.projectSupplier = { testData.project }
    testDataService.saveTestData(testData.root)
  }

  @AfterEach
  fun cleanup() {
    testDataService.cleanTestData(testData.root)
  }

  @ProjectJWTAuthTestMethod
  @Test
  fun `denies access for user without the language permission - update`() {
    userAccount = testData.translateEnOnlyUser
    performUpdate("de").andIsForbidden
  }

  @ProjectJWTAuthTestMethod
  @Test
  fun `denies viewing other languages after the only permitted language is deleted`() {
    userAccount = testData.commentAndTasksScopeViewEnOnlyUser
    performProjectAuthGet("/translations/de").andIsOk.andAssertThatJson { node("de").isAbsent() }
    languageService.deleteLanguage(testData.englishLanguage.id)
    performProjectAuthGet("/translations/de").andIsForbidden
  }

  @ProjectJWTAuthTestMethod
  @Test
  fun `allows access for user with language permission - update`() {
    userAccount = testData.translateEnOnlyUser
    performUpdate("en").andIsOk
  }

  @ProjectJWTAuthTestMethod
  @Test
  fun `allows access for user with all language permissions - update`() {
    userAccount = testData.translateAllUser
    performUpdate("en").andIsOk
  }

  @ProjectJWTAuthTestMethod
  @Test
  fun `denies access for user without the language permission - create key`() {
    userAccount = testData.keysCreateTranslateEnOnlyUser
    performCreate("new key", mapOf("en" to "en", "de" to "de")).andIsForbidden
    keyService.find(testData.project.id, "new key", null).assert.isNull()
  }

  @ProjectJWTAuthTestMethod
  @Test
  fun `allows creating key with empty values for non-permitted languages, stored as untranslated`() {
    userAccount = testData.keysCreateTranslateEnOnlyUser
    performCreate("new key", mapOf("en" to "en", "de" to ""))
      .andIsOk
      .andAssertThatJson {
        node("translations.en.state").isEqualTo("TRANSLATED")
        node("translations.de.state").isEqualTo("UNTRANSLATED")
      }
  }

  @ProjectJWTAuthTestMethod
  @Test
  fun `denies creating plural key with empty value for non-permitted language`() {
    userAccount = testData.keysCreateTranslateEnOnlyUser
    performCreate(
      "new key",
      mapOf("en" to "{count, plural, one {# item} other {# items}}", "de" to ""),
    ).andIsForbidden
    keyService.find(testData.project.id, "new key", null).assert.isNull()
  }

  @ProjectJWTAuthTestMethod
  @Test
  fun `denies creating key for user without keys create permission`() {
    userAccount = testData.keysEditTranslateUser
    performCreate("new key", mapOf("en" to "en")).andIsForbidden
    keyService.find(testData.project.id, "new key", null).assert.isNull()
  }

  @ProjectJWTAuthTestMethod
  @Test
  fun `denies access for user without the language permission - set outdated`() {
    userAccount = testData.stateChangeScopeUser
    performSetOutdated(testData.germanTranslation.id).andIsForbidden
    translationService
      .get(testData.germanTranslation.id)
      .outdated.assert
      .isFalse()
  }

  @ProjectJWTAuthTestMethod
  @Test
  fun `allows access for user with language permission - set outdated`() {
    userAccount = testData.stateChangeScopeUser
    performSetOutdated(testData.englishTranslation.id).andIsOk
  }

  @ProjectJWTAuthTestMethod
  @Test
  fun `denies access for user without the language permission - set state`() {
    userAccount = testData.translateEnOnlyUser
    performSetState(testData.germanTranslation.id).andIsForbidden
  }

  @ProjectJWTAuthTestMethod
  @Test
  fun `allows access for user with language permission - set state`() {
    userAccount = testData.reviewEnOnlyUser
    performSetState(testData.englishTranslation.id).andIsOk
  }

  @ProjectJWTAuthTestMethod
  @Test
  fun `denies access for user with language permission - set state`() {
    userAccount = testData.translateEnOnlyUser
    performSetState(testData.englishTranslation.id).andIsForbidden
  }

  @ProjectJWTAuthTestMethod
  @Test
  fun `denies access for user with all language permissions - set state`() {
    userAccount = testData.translateAllUser
    performSetState(testData.englishTranslation.id).andIsForbidden
  }

  @ProjectJWTAuthTestMethod
  @Test
  fun `allows access for user with all language permissions - set state`() {
    userAccount = testData.reviewAllUser
    performSetState(testData.englishTranslation.id).andIsOk
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `returns only permitted languages (all translation endpoint)`() {
    userAccount = testData.viewEnOnlyUser
    performProjectAuthGet("/translations/en,de")
      .andAssertThatJson {
        node("de").isAbsent()
        node("en").isPresent
      }.andIsOk
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `omits a language that is being deleted (all translation endpoint)`() {
    executeInNewTransaction {
      languageService.getEntity(testData.germanLanguage.id).deletedAt = Date()
    }
    userAccount = testData.translateAllUser
    performProjectAuthGet("/translations/en,de").andIsOk.andAssertThatJson {
      node("de").isAbsent()
      node("en").isPresent
    }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `returns only permitted languages (translation view endpoint)`() {
    userAccount = testData.viewEnOnlyUser
    performProjectAuthGet("/translations?languages=en&languages=de")
      .andAssertThatJson {
        node("_embedded.keys[0].translations.de").isAbsent()
        node("_embedded.keys[0].translations.en").isPresent
      }.andIsOk
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `returns only permitted languages from languagesToReturn`() {
    userAccount = testData.translateUser
    performProjectAuthPut(
      "/translations",
      SetTranslationsWithKeyDto(
        key = "key",
        translations = mapOf("en" to "changed"),
        languagesToReturn = setOf("en", "de"),
      ),
    ).andIsOk.andAssertThatJson {
      node("translations").isObject.containsOnlyKeys("en")
    }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `translation memory does not suggest in language the user cannot view`() {
    userAccount = testData.translateUser
    performSuggestTranslationMemory(testData.germanLanguage.id).andIsForbidden
    performSuggestTranslationMemory(testData.englishLanguage.id).andIsOk
  }

  private fun performSuggestTranslationMemory(targetLanguageId: Long) =
    performProjectAuthPost(
      "/suggest/translation-memory",
      SuggestRequestDto(targetLanguageId = targetLanguageId, baseText = "text"),
    )

  private fun performUpdate(lang: String) =
    performProjectAuthPut(
      "/translations",
      SetTranslationsWithKeyDto(
        "key",
        null,
        mutableMapOf(lang to lang),
      ),
    )

  private fun performCreate(
    keyName: String,
    translations: Map<String, String>,
  ) = performProjectAuthPost(
    "/translations",
    SetTranslationsWithKeyDto(keyName, null, translations),
  )

  private fun performSetOutdated(translationId: Long) =
    performProjectAuthPut(
      "/translations/$translationId/set-outdated-flag/true",
    )

  private fun performSetState(translationId: Long) =
    performProjectAuthPut(
      "/translations/$translationId/set-state/REVIEWED",
    )
}
