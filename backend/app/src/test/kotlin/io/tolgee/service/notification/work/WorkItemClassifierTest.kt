package io.tolgee.service.notification.work

import io.tolgee.ProjectAuthControllerTest
import io.tolgee.development.testDataBuilder.builders.TranslationBuilder
import io.tolgee.development.testDataBuilder.data.WorkNotificationsTestData
import io.tolgee.fixtures.andIsOk
import io.tolgee.model.enums.SystemActor
import io.tolgee.model.enums.TranslationState
import io.tolgee.model.enums.TranslationSuggestionState
import io.tolgee.model.enums.aiReview.AiReviewStatus
import io.tolgee.model.notifications.NotificationAudience
import io.tolgee.model.notifications.NotificationType
import io.tolgee.model.notifications.WorkReason
import io.tolgee.service.notification.work.NotificationPendingRepository.DueItem
import io.tolgee.testing.annotations.ProjectJWTAuthTestMethod
import io.tolgee.testing.assert
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.jdbc.core.JdbcTemplate
import java.time.Duration
import java.util.Date

class WorkItemClassifierTest : ProjectAuthControllerTest("/v2/projects/") {
  private lateinit var testData: WorkNotificationsTestData

  @Autowired
  lateinit var jdbcTemplate: JdbcTemplate

  @Autowired
  lateinit var classifier: WorkItemClassifier

  @Autowired
  lateinit var projectFlags: NotificationProjectFlags

  @Autowired
  lateinit var expander: NotificationRevisionExpander

  @Autowired
  lateinit var notificationPendingRepository: NotificationPendingRepository

  private var nextPendingId = 1L

  private val reviewingProject = ProjectFlags(qaOn = true, qaDisabledLanguageIds = emptySet(), usesReviews = true)

  @BeforeEach
  fun setup() {
    testData = WorkNotificationsTestData()
  }

  @AfterEach
  fun cleanup() {
    clearForcedDate()
    testDataService.cleanTestData(testData.root)
  }

  @Test
  fun `reasons in order`() {
    val outdatedAndQa = testData.addGermanCase("c.outdated.qa", "A", outdated = true, openQaIssue = true)
    val qaAndLowScore =
      testData.addGermanCase("c.qa.low", "B", openQaIssue = true, aiReviewStatus = AiReviewStatus.BELOW_THRESHOLD)
    val lowScore = testData.addGermanCase("c.low", "C", aiReviewStatus = AiReviewStatus.SCORE_ONLY_FAIL)
    val notReviewed = testData.addGermanCase("c.translated", "D")
    val reviewed = testData.addGermanCase("c.reviewed", "E", state = TranslationState.REVIEWED)
    save()

    val result = classify(reviewingProject, outdatedAndQa, qaAndLowScore, lowScore, notReviewed, reviewed)

    result.associate { it.itemId to (it.reason to it.audience) }.assert.isEqualTo(
      mapOf(
        outdatedAndQa.self.id to (WorkReason.OUTDATED to NotificationAudience.EDIT),
        qaAndLowScore.self.id to (WorkReason.QA_ISSUE to NotificationAudience.EDIT),
        lowScore.self.id to (WorkReason.LOW_SCORE to NotificationAudience.EDIT),
        notReviewed.self.id to (WorkReason.NOT_REVIEWED to NotificationAudience.REVIEW),
      ),
    )
  }

  @Test
  fun `a QA issue counts only where QA is on, and not reviewed only in reviewing projects`() {
    val qaIssue = testData.addGermanCase("c.qa", "A", openQaIssue = true)
    save()
    val germanId = testData.german.self.id

    classify(reviewingProject.copy(qaDisabledLanguageIds = setOf(germanId)), qaIssue)
      .single()
      .reason.assert
      .isEqualTo(WorkReason.NOT_REVIEWED)
    classify(reviewingProject.copy(qaOn = false, usesReviews = false), qaIssue).assert.isEmpty()
  }

  @Test
  fun `AI-approved translation is not work`() {
    val approved =
      testData.addGermanCase(
        "c.approved",
        "A",
        state = TranslationState.REVIEWED,
        aiReviewStatus = AiReviewStatus.APPROVED,
        openQaIssue = true,
      )
    save()

    classify(reviewingProject, approved).assert.isEmpty()
  }

  @Test
  fun `empty translation without clear is not work`() {
    val empty = testData.addGermanCase("c.empty", "", outdated = true)
    val missingText = testData.addGermanCase("c.null", null, outdated = true)
    save()

    classify(reviewingProject, empty, missingText).assert.isEmpty()
  }

  @Test
  fun `cleared and still empty is a new key for that language`() {
    val cleared = testData.addGermanCase("c.cleared", "")
    save()

    val result = classify(reviewingProject, translationItem(cleared, cleared = true)).single()

    result.type.assert.isEqualTo(NotificationType.NEW_KEYS)
    result.itemId.assert.isEqualTo(cleared.self.key.id)
    result.languageId.assert.isEqualTo(testData.german.self.id)
    result.audience.assert.isEqualTo(NotificationAudience.EDIT)
    result.reason.assert.isNull()
  }

  @Test
  fun `cleared and refilled is a translation to check`() {
    val refilled = testData.addGermanCase("c.refilled", "Neu")
    save()

    val result = classify(reviewingProject, translationItem(refilled, cleared = true)).single()

    result.type.assert.isEqualTo(NotificationType.TRANSLATIONS_TO_CHECK)
    result.itemId.assert.isEqualTo(refilled.self.id)
    result.reason.assert.isEqualTo(WorkReason.NOT_REVIEWED)
  }

  @Test
  fun `new key is work and soft-deleted key is not`() {
    save()
    val keyId = testData.cartPay.self.id
    val newKey = newKeyItem(keyId)

    classify(reviewingProject, newKey)
      .single()
      .let { it.type to it.audience }
      .assert
      .isEqualTo(NotificationType.NEW_KEYS to NotificationAudience.EDIT)

    jdbcTemplate.update("update key set deleted_at = now() where id = ?", keyId)
    classify(reviewingProject, newKey).assert.isEmpty()
  }

  @Test
  fun `deleted language drops the item without error`() {
    val german = testData.addGermanCase("c.german", "A", outdated = true)
    save()
    jdbcTemplate.update("update language set deleted_at = now() where id = ?", testData.french.self.id)

    classify(reviewingProject, testData.cartTotalFr, german)
      .map { it.itemId }
      .assert
      .containsExactly(german.self.id)
  }

  @Test
  fun `active suggestion is work and a declined one is not`() {
    val active = testData.addGermanSuggestion(TranslationSuggestionState.ACTIVE)
    val declined = testData.addGermanSuggestion(TranslationSuggestionState.DECLINED)
    save()
    val keyId = testData.cartPay.self.id
    val germanId = testData.german.self.id

    val result =
      classifier.classify(
        listOf(
          dueItem("SUGGESTIONS", active.id, keyId, germanId),
          dueItem("SUGGESTIONS", declined.id, keyId, germanId),
        ),
        reviewingProject,
      )

    result.single().let { Triple(it.itemId, it.languageId, it.audience) }.assert.isEqualTo(
      Triple(active.id, germanId, NotificationAudience.ACCEPT),
    )
  }

  @Test
  fun `pending items of one translation are merged and a system actor is nobody's change`() {
    val outdated = testData.addGermanCase("c.merge", "A", outdated = true)
    save()

    val result =
      classifier
        .classify(
          listOf(
            translationItem(outdated, authorId = testData.anna.id, systemActor = SystemActor.AI_TRANSLATOR),
            translationItem(outdated, authorId = testData.tom.self.id),
          ),
          reviewingProject,
        ).single()

    result.pendingIds.assert.hasSize(2)
    result.authorIds.assert.containsExactly(testData.tom.self.id)
    result.hasSystemActor.assert.isTrue()
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `project reviews after 10 human reviews in 90 days and AI reviews do not count`() {
    setForcedDate(Date(T0))
    save()
    projectSupplier = { testData.project }
    val translationId = testData.cartTotalDe.self.id

    repeat(9) {
      setState(translationId, "REVIEWED")
      setState(translationId, "TRANSLATED")
    }
    addAiReviewerRevision(translationId)
    jdbcTemplate.update(
      "insert into notification_review_day (project_id, day, count) values (?, ?, 50)",
      testData.project.id,
      java.sql.Date(T0 - Duration.ofDays(91).toMillis()),
    )
    expandPending()
    projectFlags
      .load(testData.project.id)
      .usesReviews.assert
      .isFalse()

    setState(translationId, "REVIEWED")
    expandPending()
    projectFlags
      .load(testData.project.id)
      .usesReviews.assert
      .isTrue()
  }

  private fun save() {
    testDataService.saveTestData(testData.root)
    userAccount = testData.anna
  }

  private fun classify(
    flags: ProjectFlags,
    vararg translations: TranslationBuilder,
  ): List<ClassifiedItem> = classifier.classify(translations.map { translationItem(it) }, flags)

  private fun classify(
    flags: ProjectFlags,
    vararg items: DueItem,
  ): List<ClassifiedItem> = classifier.classify(items.toList(), flags)

  private fun translationItem(
    translation: TranslationBuilder,
    cleared: Boolean = false,
    authorId: Long? = testData.anna.id,
    systemActor: SystemActor? = null,
  ): DueItem =
    dueItem(
      "TRANSLATIONS_TO_CHECK",
      translation.self.id,
      translation.self.key.id,
      translation.self.language.id,
      cleared,
      authorId,
      systemActor,
    )

  private fun newKeyItem(keyId: Long) = dueItem("NEW_KEYS", keyId, keyId, 0)

  private fun dueItem(
    type: String,
    itemId: Long,
    keyId: Long,
    languageId: Long,
    cleared: Boolean = false,
    authorId: Long? = testData.anna.id,
    systemActor: SystemActor? = null,
  ) = DueItem(
    id = nextPendingId++,
    type = type,
    itemId = itemId,
    keyId = keyId,
    languageId = languageId,
    createdAt = Date(),
    flagWaitSince = null,
    qaStale = false,
    aiReviewPending = false,
    cleared = cleared,
    authorId = authorId,
    systemActor = systemActor?.name,
  )

  private fun setState(
    translationId: Long,
    state: String,
  ) {
    performProjectAuthPut("translations/$translationId/set-state/$state").andIsOk
  }

  private fun addAiReviewerRevision(translationId: Long) {
    val revisionId = jdbcTemplate.queryForObject("select nextval('hibernate_sequence')", Long::class.java)!!
    jdbcTemplate.update(
      "insert into activity_revision (id, timestamp, project_id, system_actor) values (?, ?, ?, 'AI_REVIEWER')",
      revisionId,
      java.sql.Timestamp(T0),
      testData.project.id,
    )
    jdbcTemplate.update(
      """
      insert into activity_modified_entity (activity_revision_id, entity_class, entity_id, revision_type, modifications)
      values (?, 'Translation', ?, 1, cast(? as jsonb))
      """,
      revisionId,
      translationId,
      """{"state": {"old": "TRANSLATED", "new": "REVIEWED"}}""",
    )
    notificationPendingRepository.insertPendingRevision(revisionId, testData.project.id, Date(T0))
  }

  private fun expandPending() {
    executeInNewTransaction {
      notificationPendingRepository
        .findPendingRevisions(testData.project.id, 100)
        .forEach { expander.expandRevisionWithinBudget(it, NotificationWorkBudget(System.nanoTime(), 10_000)) }
    }
  }

  companion object {
    private const val T0 = 1_800_000_000_000
  }
}
