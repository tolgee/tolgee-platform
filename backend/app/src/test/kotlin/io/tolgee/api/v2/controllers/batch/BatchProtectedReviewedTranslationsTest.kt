package io.tolgee.api.v2.controllers.batch

import io.tolgee.ProjectAuthControllerTest
import io.tolgee.development.testDataBuilder.data.BatchProtectedReviewedTestData
import io.tolgee.fixtures.andAssertThatJson
import io.tolgee.fixtures.andIsOk
import io.tolgee.fixtures.waitForNotThrowing
import io.tolgee.model.Language
import io.tolgee.model.UserAccount
import io.tolgee.model.enums.Scope
import io.tolgee.model.enums.TranslationProtection
import io.tolgee.model.enums.TranslationState
import io.tolgee.model.key.Key
import io.tolgee.model.translation.Translation
import io.tolgee.testing.annotations.ProjectApiKeyAuthTestMethod
import io.tolgee.testing.annotations.ProjectJWTAuthTestMethod
import io.tolgee.testing.assert
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired

class BatchProtectedReviewedTranslationsTest : ProjectAuthControllerTest("/v2/projects/") {
  @Autowired
  lateinit var batchJobTestBase: BatchJobTestBase

  private lateinit var testData: BatchProtectedReviewedTestData

  @BeforeEach
  fun setup() {
    batchJobTestBase.setup()
    testData = BatchProtectedReviewedTestData()
    projectSupplier = { testData.project }
  }

  @AfterEach
  fun clean() {
    testDataService.cleanTestData(testData.root)
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `translator's clear job keeps reviewed translations`() {
    saveAs(testData.translator)
    runJob("clear-translations", "languageIds")
    assertGermanReviewKept()
    german(testData.translatedKey).text.assert.isNull()
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `translator's copy job keeps reviewed translations`() {
    saveAs(testData.translator)
    runJob("copy-translations", "targetLanguageIds", params = mapOf("sourceLanguageId" to testData.czech.id))
    assertGermanReviewKept()
    german(testData.translatedKey).text.assert.isEqualTo("czech")
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `translator's pre-translate job keeps reviewed translations`() {
    saveAs(testData.batchTranslator)
    runJob("pre-translate-by-tm", "targetLanguageIds")
    assertGermanReviewKept()
    german(testData.translatedKey).text.assert.isEqualTo("approved")
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `translator's machine translate job keeps reviewed translations`() {
    saveAs(testData.batchTranslator)
    runJob("machine-translate", "targetLanguageIds")
    assertGermanReviewKept()
    german(testData.translatedKey).text.assert.contains("translated with GOOGLE")
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `translator cannot reach reviewed translations through a language id of another project`() {
    saveAs(testData.batchTranslator)
    runJob("machine-translate", "targetLanguageIds", listOf(testData.germanOfAnotherProject))
    assertGermanReviewKept()
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `activity does not expose which languages were protected`() {
    saveAs(testData.translator)
    runJob("clear-translations", "languageIds")
    waitForNotThrowing(pollTime = 200, timeout = 10_000) {
      performProjectAuthGet("activity").andIsOk.andAssertThatJson {
        node("_embedded.activities[0].params.languageIds").isArray.hasSize(1)
        node("_embedded.activities[0].params.protectedReviewedLanguageIds").isAbsent()
      }
    }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `job changes reviewed translations only in languages the user can review`() {
    saveAs(testData.czechBatchReviewer)
    runJob("machine-translate", "targetLanguageIds", listOf(testData.german, testData.czech))
    assertGermanReviewKept()
    translation(testData.reviewedKey, testData.czech).text.assert.contains("translated with GOOGLE")
    runJob("clear-translations", "languageIds", listOf(testData.german, testData.czech))
    assertGermanReviewKept()
    translation(testData.reviewedKey, testData.czech).text.assert.isNull()
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `reviewer's jobs change reviewed translations`() {
    saveAs(testData.batchReviewer)
    runJob("machine-translate", "targetLanguageIds")
    german(testData.reviewedKey).text.assert.contains("translated with GOOGLE")
    runJob("clear-translations", "languageIds")
    german(testData.reviewedKey).text.assert.isNull()
  }

  @Test
  @ProjectApiKeyAuthTestMethod(scopes = [Scope.TRANSLATIONS_EDIT])
  fun `job started with API key without the state scope keeps reviewed translations`() {
    saveAs(testData.user)
    runJob("clear-translations", "languageIds")
    assertGermanReviewKept()
    german(testData.translatedKey).text.assert.isNull()
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `translator's job changes reviewed translations when they are not protected`() {
    testData.project.translationProtection = TranslationProtection.NONE
    saveAs(testData.translator)
    runJob("clear-translations", "languageIds")
    german(testData.reviewedKey).text.assert.isNull()
  }

  private fun saveAs(user: UserAccount) {
    testDataService.saveTestData(testData.root)
    userAccount = user
  }

  private fun runJob(
    job: String,
    languagesField: String,
    languages: List<Language> = listOf(testData.german),
    params: Map<String, Any> = emptyMap(),
  ) {
    val body =
      mapOf(
        "keyIds" to listOf(testData.reviewedKey.id, testData.translatedKey.id),
        languagesField to languages.map { it.id },
      ) + params
    batchJobTestBase.waitForJobCompleted(performProjectAuthPost("start-batch-job/$job", body).andIsOk)
  }

  private fun assertGermanReviewKept() {
    val translation = german(testData.reviewedKey)
    translation.text.assert.isEqualTo("approved")
    translation.state.assert.isEqualTo(TranslationState.REVIEWED)
  }

  private fun german(key: Key): Translation = translation(key, testData.german)

  private fun translation(
    key: Key,
    language: Language,
  ): Translation = translationService.getTranslations(listOf(key.id), listOf(language.id)).single()
}
