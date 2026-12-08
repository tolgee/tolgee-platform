package io.tolgee.service.notification.work

import io.tolgee.ProjectAuthControllerTest
import io.tolgee.development.testDataBuilder.data.WorkNotificationsTestData
import io.tolgee.dtos.request.key.CreateKeyDto
import io.tolgee.fixtures.andIsCreated
import io.tolgee.fixtures.waitForNotThrowing
import io.tolgee.testing.annotations.ProjectJWTAuthTestMethod
import io.tolgee.testing.assert
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.jdbc.core.JdbcTemplate
import java.time.Duration

class WorkNotificationsPipelineTest : ProjectAuthControllerTest("/v2/projects/") {
  private lateinit var testData: WorkNotificationsTestData

  @Autowired
  lateinit var jdbcTemplate: JdbcTemplate

  @Autowired
  lateinit var sweeper: NotificationWorkSweeper

  @BeforeEach
  fun setup() {
    testData = WorkNotificationsTestData()
    testDataService.saveTestData(testData.root)
    userAccount = testData.anna
    projectSupplier = { testData.project }
  }

  @AfterEach
  fun cleanup() {
    clearForcedDate()
    testDataService.cleanTestData(testData.root)
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `key created through the API reaches another member's bell`() {
    performProjectAuthPost("keys", CreateKeyDto(name = "checkout.title")).andIsCreated
    moveCurrentDate(Duration.ofSeconds(31))

    sweeper.sweep()

    waitForNotThrowing(pollTime = 100, timeout = 10_000) {
      newKeysNumberOf(testData.eva.self.id).assert.containsExactly(1)
    }
    newKeysNumberOf(testData.anna.id).assert.isEmpty()
  }

  private fun newKeysNumberOf(userId: Long): List<Int?> =
    jdbcTemplate.queryForList(
      "select number from notification where user_id = ? and project_id = ? and type = 'NEW_KEYS'",
      Int::class.java,
      userId,
      testData.project.id,
    )
}
