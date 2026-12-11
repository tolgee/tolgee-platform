package io.tolgee.ee.notification

import io.tolgee.ProjectAuthControllerTest
import io.tolgee.constants.Feature
import io.tolgee.development.testDataBuilder.data.WorkNotificationsTestData
import io.tolgee.dtos.request.translation.SetTranslationsWithKeyDto
import io.tolgee.ee.component.PublicEnabledFeaturesProvider
import io.tolgee.ee.data.translationSuggestion.CreateTranslationSuggestionRequest
import io.tolgee.fixtures.andIsOk
import io.tolgee.service.notification.work.NotificationPendingRepository
import io.tolgee.service.notification.work.NotificationRevisionExpander
import io.tolgee.service.notification.work.NotificationWorkBudget
import io.tolgee.testing.annotations.ProjectJWTAuthTestMethod
import io.tolgee.testing.assert
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.jdbc.core.JdbcTemplate

class NotificationExpansionEeTest : ProjectAuthControllerTest("/v2/projects/") {
  private lateinit var testData: WorkNotificationsTestData

  @Autowired
  lateinit var jdbcTemplate: JdbcTemplate

  @Autowired
  lateinit var expander: NotificationRevisionExpander

  @Autowired
  lateinit var notificationPendingRepository: NotificationPendingRepository

  @Autowired
  lateinit var enabledFeaturesProvider: PublicEnabledFeaturesProvider

  @BeforeEach
  fun setup() {
    enabledFeaturesProvider.forceEnabled = setOf(Feature.BRANCHING)
    testData = WorkNotificationsTestData()
    projectSupplier = { testData.project }
  }

  @AfterEach
  fun cleanup() {
    enabledFeaturesProvider.forceEnabled = null
    testDataService.cleanTestData(testData.root)
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `suggestion created`() {
    testData.enableSuggestions()
    save()
    val keyId = testData.cartTotal.self.id
    val germanId = testData.german.self.id

    performProjectAuthPost(
      "languages/$germanId/key/$keyId/suggestion",
      CreateTranslationSuggestionRequest(translation = "Gesamtsumme"),
    ).andIsOk
    processPending()

    val suggestionId =
      jdbcTemplate.queryForObject(
        "select id from translation_suggestion where key_id = ? and language_id = ?",
        Long::class.java,
        keyId,
        germanId,
      )
    items().assert.containsExactly(listOf("SUGGESTIONS", suggestionId, keyId, germanId))
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `a key in a non-default branch creates no item`() {
    testData.addBranches()
    save()

    setGerman("feature.key", "feature")
    processPending()
    items().assert.isEmpty()

    setGerman("main.key", "main")
    processPending()
    items().map { it[0] }.assert.containsExactly("TRANSLATIONS_TO_CHECK")
  }

  private fun save() {
    testDataService.saveTestData(testData.root)
    userAccount = testData.anna
  }

  private fun setGerman(
    keyName: String,
    branchName: String,
  ) {
    performProjectAuthPut(
      "translations",
      SetTranslationsWithKeyDto(key = keyName, branch = branchName, translations = mapOf("de" to "Neu")),
    ).andIsOk
  }

  private fun processPending() {
    executeInNewTransaction {
      notificationPendingRepository
        .findPendingRevisions(testData.project.id, 100)
        .forEach { expander.expandRevisionWithinBudget(it, NotificationWorkBudget(System.nanoTime(), 10_000)) }
    }
  }

  private fun items(): List<List<Any?>> =
    jdbcTemplate.query(
      "select type, item_id, key_id, language_id from notification_pending_item where project_id = ? order by id",
      { rs, _ -> listOf(rs.getString(1), rs.getLong(2), rs.getLong(3), rs.getLong(4)) },
      testData.project.id,
    )
}
