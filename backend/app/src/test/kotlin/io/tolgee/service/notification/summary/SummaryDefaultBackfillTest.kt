package io.tolgee.service.notification.summary

import io.tolgee.AbstractSpringTest
import io.tolgee.development.testDataBuilder.builders.UserAccountBuilder
import io.tolgee.development.testDataBuilder.data.SummaryDefaultTestData
import io.tolgee.testing.assert
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.core.io.ClassPathResource
import org.springframework.jdbc.core.JdbcTemplate

class SummaryDefaultBackfillTest : AbstractSpringTest() {
  private lateinit var testData: SummaryDefaultTestData

  @Autowired
  lateinit var jdbcTemplate: JdbcTemplate

  @BeforeEach
  fun setup() {
    testData = SummaryDefaultTestData()
    testDataService.saveTestData(testData.root)
    jdbcTemplate.update(
      "update activity_revision set timestamp = now() - interval '7 months' where author_id = ?",
      testData.stale.self.id,
    )
    jdbcTemplate.execute(ClassPathResource("db/changelog/summaryDefaultWeekly.sql").inputStream.reader().readText())
  }

  @AfterEach
  fun cleanup() {
    testDataService.cleanTestData(testData.root)
  }

  @Test
  fun `people with matching activity in the last 6 months get a weekly summary with the matching lines`() {
    testData.translator.assertSummary("WEEKLY", mapOf("TRANSLATIONS_TO_CHECK" to true))
    testData.reviewer.assertSummary("WEEKLY", mapOf("TRANSLATIONS_TO_CHECK" to true))
    testData.decider.assertSummary("WEEKLY", mapOf("SUGGESTIONS" to true))
    testData.importer.assertSummary("WEEKLY", mapOf("NEW_KEYS" to true))
  }

  @Test
  fun `older or other activity, deleted people and a chosen frequency stay as they are`() {
    testData.stale.assertSummary("OFF", emptyMap())
    testData.commenter.assertSummary("OFF", emptyMap())
    testData.deleted.assertSummary("OFF", emptyMap())
    testData.chosenDaily.assertSummary("DAILY", emptyMap())
  }

  @Test
  fun `an existing email switch is kept`() {
    testData.newKeysEmailOff.assertSummary("WEEKLY", mapOf("NEW_KEYS" to false))
  }

  private fun UserAccountBuilder.assertSummary(
    frequency: String,
    emailSwitches: Map<String, Boolean>,
  ) {
    jdbcTemplate
      .queryForObject("select summary_frequency from user_account where id = ?", String::class.java, self.id)
      .assert
      .isEqualTo(frequency)
    jdbcTemplate
      .query(
        "select \"group\", enabled from notification_setting where user_id = ? and channel = 'EMAIL'",
        { rs, _ -> rs.getString(1) to rs.getBoolean(2) },
        self.id,
      ).toMap()
      .assert
      .isEqualTo(emailSwitches)
  }
}
