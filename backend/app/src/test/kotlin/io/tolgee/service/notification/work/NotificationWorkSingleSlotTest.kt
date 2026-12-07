package io.tolgee.service.notification.work

import io.tolgee.ProjectAuthControllerTest
import io.tolgee.development.testDataBuilder.data.WorkNotificationsTestData
import io.tolgee.dtos.request.translation.SetTranslationsWithKeyDto
import io.tolgee.fixtures.andIsOk
import io.tolgee.testing.annotations.ProjectJWTAuthTestMethod
import io.tolgee.testing.assert
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.jdbc.core.JdbcTemplate

@SpringBootTest(
  properties = [
    "tolgee.batch.concurrency=1",
    "tolgee.notifications.run-budget-single-slot-in-ms=0",
    "tolgee.notifications.page-size=2",
  ],
)
class NotificationWorkSingleSlotTest : ProjectAuthControllerTest("/v2/projects/") {
  private lateinit var testData: WorkNotificationsTestData

  @Autowired
  lateinit var jdbcTemplate: JdbcTemplate

  @Autowired
  lateinit var runner: NotificationWorkRunner

  @BeforeEach
  fun setup() {
    testData = WorkNotificationsTestData()
    testDataService.saveTestData(testData.root)
    userAccount = testData.anna
    projectSupplier = { testData.project }
  }

  @AfterEach
  fun cleanup() {
    testDataService.cleanTestData(testData.root)
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `with one batch slot the run stops after the short budget`() {
    repeat(3) {
      performProjectAuthPut(
        "translations",
        SetTranslationsWithKeyDto(key = "cart.total", translations = mapOf("de" to "v$it")),
      ).andIsOk
    }

    executeInNewTransaction { runner.run(testData.project.id) }

    jdbcTemplate
      .queryForObject(
        "select count(*) from notification_pending_revision where project_id = ?",
        Int::class.java,
        testData.project.id,
      ).assert
      .isEqualTo(2)
  }
}
