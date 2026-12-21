package io.tolgee.service.notification.work

import io.tolgee.ProjectAuthControllerTest
import io.tolgee.development.testDataBuilder.builders.TranslationBuilder
import io.tolgee.development.testDataBuilder.builders.TranslationCommentBuilder
import io.tolgee.development.testDataBuilder.data.WorkNotificationsTestData
import io.tolgee.fixtures.andIsOk
import io.tolgee.model.enums.SystemActor
import io.tolgee.model.enums.TranslationState
import io.tolgee.model.enums.TranslationSuggestionState
import io.tolgee.model.enums.aiReview.AiReviewStatus
import io.tolgee.model.notifications.NotificationAudience
import io.tolgee.model.notifications.NotificationType
import io.tolgee.model.notifications.WorkReason
import io.tolgee.repository.notification.DueItem
import io.tolgee.repository.notification.NotificationPendingRepository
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

  private fun flags(
    qaOn: Boolean = true,
    qaDisabledLanguageIds: Set<Long> = emptySet(),
  ) = ProjectFlags(qaOn, qaDisabledLanguageIds, baseLanguageId = testData.englishLanguage.id)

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

    val result = classify(flags(), outdatedAndQa, qaAndLowScore, lowScore, notReviewed, reviewed)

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
  fun `a QA issue counts only where QA is on`() {
    val qaIssue = testData.addGermanCase("c.qa", "A", openQaIssue = true)
    save()
    val germanId = testData.german.self.id

    classify(flags(qaDisabledLanguageIds = setOf(germanId)), qaIssue)
      .single()
      .reason.assert
      .isEqualTo(WorkReason.NOT_REVIEWED)
    classify(flags(qaOn = false), qaIssue)
      .single()
      .reason.assert
      .isEqualTo(WorkReason.NOT_REVIEWED)
  }

  @Test
  fun `a base translation is to check only for outdated, a QA issue or a low score`() {
    val changed = testData.addBaseCase("c.base.changed", "Hello")
    val withQaIssue = testData.addBaseCase("c.base.qa", "Hello", openQaIssue = true)
    save()

    classify(flags(), changed, withQaIssue)
      .map { it.itemId to it.reason }
      .assert
      .containsExactly(withQaIssue.self.id to WorkReason.QA_ISSUE)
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

    classify(flags(), approved).assert.isEmpty()
  }

  @Test
  fun `AI-approved translation whose source changed is outdated work`() {
    val approvedOutdated =
      testData.addGermanCase(
        "c.approved.outdated",
        "A",
        state = TranslationState.REVIEWED,
        aiReviewStatus = AiReviewStatus.APPROVED,
        outdated = true,
      )
    save()

    val result = classify(flags(), approvedOutdated).single()
    result.reason.assert.isEqualTo(WorkReason.OUTDATED)
    result.audience.assert.isEqualTo(NotificationAudience.EDIT)
  }

  @Test
  fun `empty translation without clear is not work`() {
    val empty = testData.addGermanCase("c.empty", "", outdated = true)
    val missingText = testData.addGermanCase("c.null", null, outdated = true)
    save()

    classify(flags(), empty, missingText).assert.isEmpty()
  }

  @Test
  fun `cleared and still empty is a new key for that language`() {
    val cleared = testData.addGermanCase("c.cleared", "")
    save()

    val result = classify(flags(), translationItem(cleared, cleared = true)).single()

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

    val result = classify(flags(), translationItem(refilled, cleared = true)).single()

    result.type.assert.isEqualTo(NotificationType.TRANSLATIONS_TO_CHECK)
    result.itemId.assert.isEqualTo(refilled.self.id)
    result.reason.assert.isEqualTo(WorkReason.NOT_REVIEWED)
  }

  @Test
  fun `new key is work and soft-deleted key is not`() {
    save()
    val keyId = testData.cartPay.self.id
    val newKey = newKeyItem(keyId)

    classify(flags(), newKey)
      .single()
      .let { it.type to it.audience }
      .assert
      .isEqualTo(NotificationType.NEW_KEYS to NotificationAudience.EDIT)

    jdbcTemplate.update("update key set deleted_at = now() where id = ?", keyId)
    classify(flags(), newKey).assert.isEmpty()
  }

  @Test
  fun `a comment counts only on a key of the default branch`() {
    testData.addBranches()
    val mainComment = testData.addComment(testData.mainKeyDe, "Is this formal enough?")
    val featureComment = testData.addComment(testData.featureKeyDe, "Is this formal enough?")
    save()

    classifier
      .classify(
        listOf(commentItem(mainComment, testData.mainKeyDe), commentItem(featureComment, testData.featureKeyDe)),
        flags(),
      ).map { it.itemId }
      .assert
      .containsExactly(mainComment.self.id)
  }

  @Test
  fun `deleted language drops the item without error`() {
    val german = testData.addGermanCase("c.german", "A", outdated = true)
    save()
    jdbcTemplate.update("update language set deleted_at = now() where id = ?", testData.french.self.id)

    classify(flags(), testData.cartTotalFr, german)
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
        flags(),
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
          flags(),
        ).single()

    result.authorIds.assert.containsExactly(testData.tom.self.id)
    result.hasSystemActor.assert.isTrue()
  }

  private fun commentItem(
    comment: TranslationCommentBuilder,
    translation: TranslationBuilder,
  ) = dueItem("COMMENT_ADDED", comment.self.id, translation.self.key.id, translation.self.language.id)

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
}
