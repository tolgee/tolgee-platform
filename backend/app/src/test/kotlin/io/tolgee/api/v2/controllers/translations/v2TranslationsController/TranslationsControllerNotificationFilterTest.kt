package io.tolgee.api.v2.controllers.translations.v2TranslationsController

import io.tolgee.ProjectAuthControllerTest
import io.tolgee.development.testDataBuilder.data.WorkNotificationsTestData
import io.tolgee.fixtures.andAssertThatJson
import io.tolgee.model.notifications.Notification
import io.tolgee.model.notifications.NotificationType
import io.tolgee.testing.annotations.ProjectJWTAuthTestMethod
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.jdbc.core.JdbcTemplate
import java.sql.Timestamp
import java.util.Date

class TranslationsControllerNotificationFilterTest : ProjectAuthControllerTest("/v2/projects/") {
  private lateinit var testData: WorkNotificationsTestData
  private lateinit var toCheck: Notification
  private lateinit var newKeys: Notification
  private lateinit var janaToCheck: Notification
  private val started = Date(1_800_000_000_000)

  @Autowired
  lateinit var jdbcTemplate: JdbcTemplate

  @BeforeEach
  fun setup() {
    testData = WorkNotificationsTestData()
    toCheck = addEvaNotification(NotificationType.TRANSLATIONS_TO_CHECK)
    newKeys = addEvaNotification(NotificationType.NEW_KEYS)
    janaToCheck = testData.addWorkNotification(testData.jana, NotificationType.TRANSLATIONS_TO_CHECK, started)
    testDataService.saveTestData(testData.root)
    projectSupplier = { testData.project }

    val eva = testData.eva.self.id
    val counted = Timestamp(started.time + 60_000)
    val before = Timestamp(started.time - 60_000)
    addItem("TRANSLATIONS_TO_CHECK", testData.cartTotalDe.self.id, "EDIT", counted, null)
    addItem("TRANSLATIONS_TO_CHECK", testData.cartTotalFr.self.id, "REVIEW", counted, null)
    addItem("TRANSLATIONS_TO_CHECK", testData.cartEmptyDe.self.id, "EDIT", counted, eva)
    addItem("TRANSLATIONS_TO_CHECK", testData.cartPayDe.self.id, "EDIT", before, null)
    addItem("NEW_KEYS", testData.cartPay.self.id, "EDIT", counted, null)
  }

  @AfterEach
  fun cleanup() {
    testDataService.cleanTestData(testData.root)
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `notification filter shows the counted keys and not the author's own`() {
    userAccount = testData.eva.self

    performProjectAuthGet("translations?filterNotification=${toCheck.id}").andAssertThatJson {
      node("_embedded.keys").isArray.hasSize(1)
      node("_embedded.keys[0].keyName").isEqualTo("cart.total")
    }
    performProjectAuthGet("translations?filterNotification=${newKeys.id}").andAssertThatJson {
      node("_embedded.keys").isArray.hasSize(1)
      node("_embedded.keys[0].keyName").isEqualTo("cart.pay")
    }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `select all of a notification or a summary window returns only its keys`() {
    userAccount = testData.eva.self

    performProjectAuthGet("translations/select-all?filterNotification=${newKeys.id}").andAssertThatJson {
      node("ids").isArray.containsExactly(testData.cartPay.self.id)
    }
    performProjectAuthGet("translations/select-all?${summaryWindow()}").andAssertThatJson {
      node("ids").isArray.containsExactly(testData.cartPay.self.id)
    }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `a notification of another user shows no keys`() {
    userAccount = testData.anna

    performProjectAuthGet("translations?filterNotification=${toCheck.id}").andAssertThatJson {
      node("_embedded").isAbsent()
    }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `notification filter has no key limit`() {
    testDataService.cleanTestData(testData.root)
    testData = WorkNotificationsTestData()
    val bulk = addEvaNotification(NotificationType.NEW_KEYS)
    val keys = testData.addKeys(1500)
    testDataService.saveTestData(testData.root)
    keys.forEach { addItem("NEW_KEYS", it.self.id, "EDIT", Timestamp(started.time + 60_000), null) }
    userAccount = testData.eva.self

    performProjectAuthGet("translations?filterNotification=${bulk.id}&size=10").andAssertThatJson {
      node("page.totalElements").isEqualTo(1500)
    }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `summary filter shows the new keys of the window and not the person's own`() {
    val inWindow = Timestamp(started.time + 60_000)
    addItem("NEW_KEYS", testData.cartEmpty.self.id, "EDIT", inWindow, null, skippedSummaryUserId = testData.eva.self.id)
    addItem("NEW_KEYS", testData.cartTotal.self.id, "EDIT", Timestamp(started.time - 60_000), null)
    userAccount = testData.eva.self

    performProjectAuthGet("translations?${summaryWindow()}").andAssertThatJson {
      node("_embedded.keys").isArray.hasSize(1)
      node("_embedded.keys[0].keyName").isEqualTo("cart.pay")
    }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `summary filter of strings to check shows the keys of the counted translations`() {
    userAccount = testData.eva.self

    performProjectAuthGet("translations?${summaryWindow()}&filterSummaryType=TRANSLATIONS_TO_CHECK")
      .andAssertThatJson {
        node("_embedded.keys").isArray.hasSize(2)
        node("_embedded.keys[0].keyName").isEqualTo("cart.total")
        node("_embedded.keys[1].keyName").isEqualTo("cart.empty")
      }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `notification and summary filters of comments show the commented keys`() {
    testDataService.cleanTestData(testData.root)
    testData = WorkNotificationsTestData()
    val comments = testData.addWorkNotification(testData.eva, NotificationType.COMMENT_ADDED, started)
    val comment =
      testData.cartPayDe.addComment {
        text = "Formal?"
        author = testData.anna
      }
    testDataService.saveTestData(testData.root)
    addItem("COMMENT_ADDED", comment.self.id, "WORK", Timestamp(started.time + 60_000), null)
    userAccount = testData.eva.self

    performProjectAuthGet("translations?filterNotification=${comments.id}").andAssertThatJson {
      node("_embedded.keys").isArray.hasSize(1)
      node("_embedded.keys[0].keyName").isEqualTo("cart.pay")
    }
    performProjectAuthGet("translations?${summaryWindow()}&filterSummaryType=COMMENT_ADDED").andAssertThatJson {
      node("_embedded.keys").isArray.hasSize(1)
      node("_embedded.keys[0].keyName").isEqualTo("cart.pay")
    }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `a 10,000-key summary window opens every key`() {
    testDataService.cleanTestData(testData.root)
    testData = WorkNotificationsTestData()
    testData.addKeys(10_000)
    testDataService.saveTestData(testData.root)
    jdbcTemplate.update(
      "insert into notification_item (project_id, type, item_id, language_id, audience, last_added_at) " +
        "select k.project_id, 'NEW_KEYS', k.id, 0, 'EDIT', ? from key k where k.project_id = ? and k.name like 'bulk.%'",
      Timestamp(started.time + 60_000),
      testData.project.id,
    )
    userAccount = testData.eva.self

    performProjectAuthGet("translations?${summaryWindow()}&size=10").andAssertThatJson {
      node("page.totalElements").isEqualTo(10_000)
    }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `notification filter leaves out an item for an audience the person is not in`() {
    addItem("TRANSLATIONS_TO_CHECK", testData.cartPayDe.self.id, "REVIEW", Timestamp(started.time + 60_000), null)
    userAccount = testData.jana.self

    performProjectAuthGet("translations?filterNotification=${janaToCheck.id}").andAssertThatJson {
      node("_embedded.keys").isArray.hasSize(2)
      node("_embedded.keys[0].keyName").isNotEqualTo("cart.pay")
      node("_embedded.keys[1].keyName").isNotEqualTo("cart.pay")
    }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `summary filter shows no keys to a person without edit languages`() {
    userAccount = testData.viewer.self

    performProjectAuthGet("translations?${summaryWindow()}").andAssertThatJson {
      node("_embedded").isAbsent()
    }
  }

  private fun summaryWindow() = "filterSummaryFrom=${started.time}&filterSummaryTo=${started.time + 120_000}"

  private fun addEvaNotification(notificationType: NotificationType) =
    testData.addWorkNotification(testData.eva, notificationType, started)

  private fun addItem(
    type: String,
    itemId: Long,
    audience: String,
    lastAddedAt: Timestamp,
    skippedUserId: Long?,
    skippedSummaryUserId: Long? = null,
  ) {
    jdbcTemplate.update(
      "insert into notification_item (project_id, type, item_id, language_id, audience, last_added_at, " +
        "skipped_user_id, skipped_summary_user_id) values (?, ?, ?, 0, ?, ?, ?, ?)",
      testData.project.id,
      type,
      itemId,
      audience,
      lastAddedAt,
      skippedUserId,
      skippedSummaryUserId,
    )
  }
}
