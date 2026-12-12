package io.tolgee.service.notification.work

import io.tolgee.AbstractSpringTest
import io.tolgee.development.testDataBuilder.data.WorkNotificationsTestData
import io.tolgee.model.notifications.NotificationAudience
import io.tolgee.model.notifications.NotificationType
import io.tolgee.model.notifications.WorkReason
import io.tolgee.repository.UserAccountRepository
import io.tolgee.service.notification.NotificationSettingsService
import io.tolgee.service.notification.ProjectNotificationRule
import io.tolgee.testing.assert
import io.tolgee.util.executeInNewTransaction
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired

class WorkRecipientsTest : AbstractSpringTest() {
  private lateinit var testData: WorkNotificationsTestData

  @Autowired
  lateinit var workRecipients: WorkRecipients

  @Autowired
  lateinit var userAccountRepository: UserAccountRepository

  @Autowired
  lateinit var notificationSettingsService: NotificationSettingsService

  @BeforeEach
  fun setup() {
    testData = WorkNotificationsTestData()
  }

  @AfterEach
  fun cleanup() {
    testDataService.cleanTestData(testData.root)
  }

  @Test
  fun `language lists hold each language once`() {
    testDataService.saveTestData(testData.root)

    val row = userAccountRepository.findWorkRecipientRows(testData.project.id, testData.tom.self.id).single()

    row.editLanguages!!
      .split(",")
      .assert
      .doesNotHaveDuplicates()
      .hasSize(2)
    row.stateLanguages!!
      .split(",")
      .assert
      .doesNotHaveDuplicates()
      .hasSize(2)
  }

  @Test
  fun `view-only gets nothing`() {
    val recipients = load()
    val viewer = recipients.single { it.userId == testData.viewer.self.id }

    listOf(newKey(), editItem(testData.german.self.id), reviewItem(), acceptItem())
      .forEach { viewer.includes(it).assert.isFalse() }
  }

  @Test
  fun `not reviewed needs review rights`() {
    val recipients = load()

    recipients
      .filter { it.includes(reviewItem()) }
      .map { it.userId }
      .assert
      .containsExactlyInAnyOrder(testData.anna.id, testData.tom.self.id, testData.eva.self.id)
  }

  @Test
  fun `review-only language gets not-reviewed items and no edit work`() {
    val rita = testData.addReviewOnlyMember()
    val recipient = load().single { it.userId == rita.self.id }

    recipient.includes(reviewItem()).assert.isTrue()
    listOf(newKey(), editItem(testData.german.self.id), acceptItem())
      .forEach { recipient.includes(it).assert.isFalse() }
    recipient.workLanguageIds.assert.containsExactly(testData.german.self.id)
  }

  @Test
  fun `the project language choice narrows review-only languages`() {
    val rita = testData.addReviewOnlyMember()
    testDataService.saveTestData(testData.root)
    executeInNewTransaction {
      notificationSettingsService.saveProjectSetting(
        rita.self,
        testData.project,
        ProjectNotificationRule(languageIds = listOf(testData.french.self.id)),
      )
    }

    workRecipients
      .load(testData.project.id)
      .single { it.userId == rita.self.id }
      .includes(reviewItem())
      .assert
      .isFalse()
  }

  @Test
  fun `accepting a suggestion needs edit and review rights`() {
    val recipients = load()

    recipients
      .filter { it.includes(acceptItem()) }
      .map { it.userId }
      .assert
      .containsExactlyInAnyOrder(testData.anna.id, testData.tom.self.id, testData.eva.self.id)
  }

  @Test
  fun `organization base permission counts`() {
    val olga = testData.addOrganizationMember()
    val recipients = load()

    recipients
      .single { it.userId == olga.self.id }
      .includes(editItem(testData.french.self.id))
      .assert
      .isTrue()
  }

  @Test
  fun `empty language list means all languages`() {
    val recipients = load()
    val marek = recipients.single { it.userId == testData.marek.self.id }
    val jana = recipients.single { it.userId == testData.jana.self.id }

    marek.includes(editItem(testData.french.self.id)).assert.isTrue()
    marek.chosenEditLanguageIds.assert.containsExactlyInAnyOrder(
      testData.englishLanguage.id,
      testData.german.self.id,
      testData.french.self.id,
    )
    jana.includes(editItem(testData.german.self.id)).assert.isTrue()
    jana.includes(editItem(testData.french.self.id)).assert.isFalse()
    jana.includes(newKey()).assert.isTrue()
  }

  @Test
  fun `owner with a direct permission is one recipient`() {
    load()
      .count { it.userId == testData.anna.id }
      .assert
      .isEqualTo(1)
  }

  @Test
  fun `deleted and disabled users are left out`() {
    val leftOut = testData.addDeletedAndDisabledEditors()
    val recipients = load()

    recipients.map { it.userId }.assert.doesNotContainAnyElementsOf(leftOut.map { it.self.id })
  }

  private fun load(): List<WorkRecipient> {
    testDataService.saveTestData(testData.root)
    return workRecipients.load(testData.project.id)
  }

  private fun newKey() = item(NotificationType.NEW_KEYS, KEY_LEVEL_LANGUAGE_ID, NotificationAudience.EDIT, null)

  private fun editItem(languageId: Long) =
    item(NotificationType.TRANSLATIONS_TO_CHECK, languageId, NotificationAudience.EDIT, WorkReason.OUTDATED)

  private fun reviewItem() =
    item(
      NotificationType.TRANSLATIONS_TO_CHECK,
      testData.german.self.id,
      NotificationAudience.REVIEW,
      WorkReason.NOT_REVIEWED,
    )

  private fun acceptItem() =
    item(NotificationType.SUGGESTIONS, testData.german.self.id, NotificationAudience.ACCEPT, null)

  private fun item(
    type: NotificationType,
    languageId: Long,
    audience: NotificationAudience,
    reason: WorkReason?,
  ) = ClassifiedItem(
    pendingIds = listOf(1),
    type = type,
    itemId = 1,
    keyId = testData.cartTotal.self.id,
    languageId = languageId,
    audience = audience,
    reason = reason,
    authorIds = emptySet(),
    hasSystemActor = false,
  )
}
