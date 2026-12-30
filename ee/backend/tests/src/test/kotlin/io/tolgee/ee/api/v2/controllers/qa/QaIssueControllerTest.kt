package io.tolgee.ee.api.v2.controllers.qa

import com.posthog.server.PostHog
import io.tolgee.ActivityTestUtil
import io.tolgee.activity.data.ActivityType
import io.tolgee.constants.Feature
import io.tolgee.constants.Message
import io.tolgee.ee.component.PublicEnabledFeaturesProvider
import io.tolgee.ee.data.qa.QaCheckIssueIgnoreRequest
import io.tolgee.ee.development.QaTestData
import io.tolgee.ee.utils.QaTestUtil
import io.tolgee.fixtures.andAssertThatJson
import io.tolgee.fixtures.andHasErrorMessage
import io.tolgee.fixtures.andIsForbidden
import io.tolgee.fixtures.andIsNoContent
import io.tolgee.fixtures.andIsOk
import io.tolgee.fixtures.assertPostHogEventReported
import io.tolgee.model.UserAccount
import io.tolgee.model.enums.qa.QaCheckType
import io.tolgee.model.enums.qa.QaIssueMessage
import io.tolgee.model.enums.qa.QaIssueState
import io.tolgee.model.qa.TranslationQaIssue
import io.tolgee.repository.qa.TranslationQaIssueRepository
import io.tolgee.testing.AuthorizedControllerTest
import net.javacrumbs.jsonunit.assertj.assertThatJson
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.web.servlet.ResultActions

@SpringBootTest
@AutoConfigureMockMvc
class QaIssueControllerTest : AuthorizedControllerTest() {
  @MockitoBean
  @Autowired
  lateinit var postHog: PostHog

  @Autowired
  private lateinit var enabledFeaturesProvider: PublicEnabledFeaturesProvider

  @Autowired
  private lateinit var qaIssueRepository: TranslationQaIssueRepository

  @Autowired
  private lateinit var activityUtil: ActivityTestUtil

  @Autowired
  lateinit var qa: QaTestUtil

  lateinit var testData: QaTestData
  private lateinit var englishTranslator: UserAccount
  private lateinit var frenchTranslator: UserAccount
  private lateinit var frenchTaskAssignee: UserAccount
  private lateinit var englishViewer: UserAccount
  private lateinit var frenchViewer: UserAccount

  private val translationUrl
    get() = "/v2/projects/${testData.project.id}/translations/${testData.frTranslation.id}"

  @BeforeEach
  fun setup() {
    enabledFeaturesProvider.forceEnabled = setOf(Feature.QA_CHECKS)
    testData = QaTestData()
    englishTranslator = testData.addMemberTranslatingOnly(testData.englishLanguage)
    frenchTaskAssignee = testData.addMemberTranslatingOnly(testData.spanishLanguage)
    testData.assignTranslateTask(frenchTaskAssignee, testData.frenchLanguage, testData.keyWithIssues)
    frenchTranslator = testData.addMemberTranslatingOnly(testData.frenchLanguage)
    englishViewer = testData.addMemberViewingOnly(testData.englishLanguage)
    frenchViewer = testData.addMemberViewingOnly(testData.frenchLanguage)
    testDataService.saveTestData(testData.root)
    qa.testData = testData
    userAccount = testData.user
  }

  @AfterEach
  fun cleanup() {
    testDataService.cleanTestData(testData.root)
    userAccount = null
    enabledFeaturesProvider.forceEnabled = null
  }

  @Test
  fun `returns persisted QA issues for a translation`() {
    qa.runChecksAndPersist(testData.frTranslation)

    performAuthGet(
      "$translationUrl/qa-issues",
    ).andIsOk.andAssertThatJson {
      node("_embedded.qaIssues").isArray.isNotEmpty
      node("_embedded.qaIssues").isArray.anySatisfy {
        assertThatJson(it).node("type").isEqualTo("CHARACTER_CASE_MISMATCH")
        assertThatJson(it).node("state").isEqualTo("OPEN")
        assertThatJson(it).node("id").isNotNull
      }
      node("_embedded.qaIssues").isArray.anySatisfy {
        assertThatJson(it).node("type").isEqualTo("PUNCTUATION_MISMATCH")
        assertThatJson(it).node("params.punctuation").isEqualTo(".")
      }
    }
  }

  @Test
  fun `does not return QA issues for a translation whose language is QA-disabled`() {
    performAuthGet(
      "/v2/projects/${testData.project.id}/translations/" +
        "${testData.disabledLangTranslationWithIssues.id}/qa-issues",
    ).andIsOk.andAssertThatJson {
      node("_embedded").isAbsent()
    }
  }

  @Test
  fun `returns empty when no QA issues exist`() {
    performAuthGet(
      "$translationUrl/qa-issues",
    ).andIsOk.andAssertThatJson {
      node("_embedded").isAbsent()
    }
  }

  @Test
  fun `replaces issues on re-run`() {
    qa.runChecksAndPersist(testData.frTranslation)

    // Re-run with clean text — no issues
    qa.runChecksAndPersist(testData.frTranslation, text = "Bonjour monde.")

    performAuthGet(
      "$translationUrl/qa-issues",
    ).andIsOk.andAssertThatJson {
      node("_embedded").isAbsent()
    }
  }

  @Test
  fun `translation list includes qaIssueCount`() {
    qa.runChecksAndPersist(testData.frTranslation)

    performAuthGet(
      "/v2/projects/${testData.project.id}/translations?sort=id",
    ).andIsOk.andAssertThatJson {
      node("_embedded.keys[0].translations.fr.qaIssueCount").isNumber.isGreaterThan(java.math.BigDecimal.ZERO)
      node("_embedded.keys[0].translations.en.qaIssueCount").isNumber.isEqualTo(java.math.BigDecimal.ZERO)
    }
  }

  @Test
  fun `ignores a QA issue`() {
    qa.runChecksAndPersist(testData.frTranslation)
    val issue = qa.getPersistedIssues(testData.frTranslation).first()

    performAuthPut(
      "$translationUrl/qa-issues/${issue.id}/ignore",
      null,
    ).andIsOk

    val updatedIssue = qaIssueRepository.findById(issue.id).get()
    assertThat(updatedIssue.state.name).isEqualTo("IGNORED")
  }

  @Test
  fun `unignores a QA issue`() {
    qa.runChecksAndPersist(testData.frTranslation)
    val issue = qa.getPersistedIssues(testData.frTranslation).first()

    // First ignore it
    performAuthPut(
      "$translationUrl/qa-issues/${issue.id}/ignore",
      null,
    ).andIsOk

    // Then unignore it
    performAuthPut(
      "$translationUrl/qa-issues/${issue.id}/unignore",
      null,
    ).andIsOk

    val updatedIssue = qaIssueRepository.findById(issue.id).get()
    assertThat(updatedIssue.state.name).isEqualTo("OPEN")
  }

  @Test
  fun `ignored state is preserved when issues are re-persisted`() {
    qa.runChecksAndPersist(testData.frTranslation)
    val issueToIgnore = qa.getPersistedIssues(testData.frTranslation).first()
    qa.ignoreIssue(issueToIgnore)

    // Re-persist with the same results (simulating a re-save)
    qa.runChecksAndPersist(testData.frTranslation)

    // The matching issue should still be IGNORED
    val matchingIssue =
      qa.getPersistedIssues(testData.frTranslation).find {
        it.type == issueToIgnore.type &&
          it.message == issueToIgnore.message &&
          it.positionStart == issueToIgnore.positionStart &&
          it.positionEnd == issueToIgnore.positionEnd
      }
    assertThat(matchingIssue).isNotNull
    assertThat(matchingIssue!!.state.name).isEqualTo("IGNORED")
  }

  @Test
  fun `ignored issues are not counted in qaIssueCount`() {
    qa.runChecksAndPersist(testData.frTranslation)
    val issues = qa.getPersistedIssues(testData.frTranslation)
    val totalIssues = issues.size

    // Ignore all issues
    issues.forEach { qa.ignoreIssue(it) }

    performAuthGet(
      "/v2/projects/${testData.project.id}/translations?sort=id",
    ).andIsOk.andAssertThatJson {
      node("_embedded.keys[0].translations.fr.qaIssueCount").isNumber.isEqualTo(java.math.BigDecimal.ZERO)
    }

    // Verify there are still persisted issues (just all ignored)
    assertThat(totalIssues).isGreaterThan(0)
  }

  @Test
  fun `ignores existing issue by params`() {
    qa.runChecksAndPersist(testData.frTranslation)
    val issue = qa.getPersistedIssues(testData.frTranslation).first()

    val request = issue.toRequest()

    performAuthPost(
      "$translationUrl/qa-issues/suppressions",
      request,
    ).andIsOk

    val updatedIssue = qaIssueRepository.findById(issue.id).get()
    assertThat(updatedIssue.state.name).isEqualTo("IGNORED")
  }

  @Test
  fun `ignores non-existing issue by params - creates new ignored issue`() {
    val request = virtualCaseMismatchRequest()

    assertThat(qa.getPersistedIssues(testData.frTranslation)).isEmpty()

    performAuthPost(
      "$translationUrl/qa-issues/suppressions",
      request,
    ).andIsOk

    val issuesAfter = qa.getPersistedIssues(testData.frTranslation)
    assertThat(issuesAfter).hasSize(1)
    assertThat(issuesAfter.first().state.name).isEqualTo("IGNORED")
    assertThat(issuesAfter.first().type).isEqualTo(QaCheckType.CHARACTER_CASE_MISMATCH)
    assertThat(issuesAfter.first().virtual).isTrue()
  }

  @Test
  fun `unignores existing issue by params`() {
    qa.runChecksAndPersist(testData.frTranslation)
    val issue = qa.getPersistedIssues(testData.frTranslation).first()

    // First ignore it
    qa.ignoreIssue(issue)

    val request = issue.toRequest()

    performAuthDelete(
      "$translationUrl/qa-issues/suppressions",
      request,
    ).andIsOk

    val updatedIssue = qaIssueRepository.findById(issue.id).get()
    assertThat(updatedIssue.state.name).isEqualTo("OPEN")
  }

  @Test
  fun `unignoring a virtual issue by id deletes it`() {
    val request = virtualCaseMismatchRequest()

    // Create a virtual issue via suppression
    performAuthPost(
      "$translationUrl/qa-issues/suppressions",
      request,
    ).andIsOk

    val issues = qa.getPersistedIssues(testData.frTranslation)
    assertThat(issues).hasSize(1)
    val virtualIssue = issues.first()
    assertThat(virtualIssue.virtual).isTrue()

    // Unignore by id should delete the virtual issue
    performAuthPut(
      "$translationUrl/qa-issues/${virtualIssue.id}/unignore",
      null,
    ).andIsOk

    assertThat(qa.getPersistedIssues(testData.frTranslation)).isEmpty()
  }

  @Test
  fun `removing a virtual issue suppression deletes it`() {
    val request = virtualCaseMismatchRequest()

    // Create a virtual issue via suppression
    performAuthPost(
      "$translationUrl/qa-issues/suppressions",
      request,
    ).andIsOk

    assertThat(qa.getPersistedIssues(testData.frTranslation).filter { it.virtual }).hasSize(1)

    // Remove suppression should delete the virtual issue
    performAuthDelete(
      "$translationUrl/qa-issues/suppressions",
      request,
    ).andIsOk

    assertThat(qa.getPersistedIssues(testData.frTranslation).filter { it.virtual }).isEmpty()
  }

  @Test
  fun `virtual flag is not inherited during re-persistence`() {
    val request =
      QaCheckIssueIgnoreRequest(
        type = QaCheckType.CHARACTER_CASE_MISMATCH,
        message = QaIssueMessage.QA_CASE_CAPITALIZE,
        replacement = "B",
        positionStart = 0,
        positionEnd = 1,
      )

    // Create a virtual ignored issue via suppression
    performAuthPost(
      "$translationUrl/qa-issues/suppressions",
      request,
    ).andIsOk

    val virtualIssues = qa.getPersistedIssues(testData.frTranslation)
    assertThat(virtualIssues).hasSize(1)
    assertThat(virtualIssues.first().virtual).isTrue()

    // Run QA checks that produce the same issue
    qa.runChecksAndPersist(testData.frTranslation)

    // The re-persisted issue should NOT be virtual
    val caseIssue =
      qa
        .getPersistedIssues(
          testData.frTranslation,
        ).find { it.type == QaCheckType.CHARACTER_CASE_MISMATCH }
    assertThat(caseIssue).isNotNull
    assertThat(caseIssue!!.virtual).isFalse()
    // But ignored state SHOULD be inherited
    assertThat(caseIssue.state.name).isEqualTo("IGNORED")
  }

  @Test
  fun `reports QA_ISSUE_IGNORED event when ignoring by id`() {
    qa.runChecksAndPersist(testData.frTranslation)
    val issue = qa.getPersistedIssues(testData.frTranslation).first()

    performAuthPut(
      "$translationUrl/qa-issues/${issue.id}/ignore",
      null,
    ).andIsOk

    assertPostHogEventReported(postHog, "QA_ISSUE_IGNORED") { data ->
      assertThat(data["checkType"]).isEqualTo(issue.type.name)
      assertThat(data["virtual"]).isEqualTo(false)
    }
  }

  @Test
  fun `reports QA_ISSUE_IGNORED event when ignoring by params (virtual)`() {
    val request = virtualCaseMismatchRequest()

    performAuthPost(
      "$translationUrl/qa-issues/suppressions",
      request,
    ).andIsOk

    assertPostHogEventReported(postHog, "QA_ISSUE_IGNORED") { data ->
      assertThat(data["checkType"]).isEqualTo("CHARACTER_CASE_MISMATCH")
      assertThat(data["virtual"]).isEqualTo(true)
    }
  }

  @Test
  fun `reports QA_ISSUE_IGNORED event when ignoring existing issue by params`() {
    qa.runChecksAndPersist(testData.frTranslation)
    val issue = qa.getPersistedIssues(testData.frTranslation).first()

    val request = issue.toRequest()

    performAuthPost(
      "$translationUrl/qa-issues/suppressions",
      request,
    ).andIsOk

    assertPostHogEventReported(postHog, "QA_ISSUE_IGNORED") { data ->
      assertThat(data["checkType"]).isEqualTo(issue.type.name)
      assertThat(data["virtual"]).isEqualTo(false)
    }
  }

  @Test
  fun `removing non-existing suppression returns 204`() {
    val request = virtualCaseMismatchRequest()

    performAuthDelete(
      "$translationUrl/qa-issues/suppressions",
      request,
    ).andIsNoContent

    assertThat(qa.getPersistedIssues(testData.frTranslation)).isEmpty()
  }

  @Test
  fun `reports QA_ISSUE_UNIGNORED event when unignoring by id`() {
    qa.runChecksAndPersist(testData.frTranslation)
    val issue = qa.getPersistedIssues(testData.frTranslation).first()
    qa.ignoreIssue(issue)

    performAuthPut(
      "$translationUrl/qa-issues/${issue.id}/unignore",
      null,
    ).andIsOk

    assertPostHogEventReported(postHog, "QA_ISSUE_UNIGNORED") { data ->
      assertThat(data["checkType"]).isEqualTo(issue.type.name)
      assertThat(data["virtual"]).isEqualTo(false)
    }
  }

  @Test
  fun `reports QA_ISSUE_UNIGNORED event when unignoring by params`() {
    qa.runChecksAndPersist(testData.frTranslation)
    val issue = qa.getPersistedIssues(testData.frTranslation).first()
    qa.ignoreIssue(issue)

    val request = issue.toRequest()

    performAuthDelete(
      "$translationUrl/qa-issues/suppressions",
      request,
    ).andIsOk

    assertPostHogEventReported(postHog, "QA_ISSUE_UNIGNORED") { data ->
      assertThat(data["checkType"]).isEqualTo(issue.type.name)
      assertThat(data["virtual"]).isEqualTo(false)
    }
  }

  @Test
  fun `ignore by id creates activity log entry`() {
    qa.runChecksAndPersist(testData.frTranslation)
    val issue = qa.getPersistedIssues(testData.frTranslation).first()

    performAuthPut(
      "$translationUrl/qa-issues/${issue.id}/ignore",
      null,
    ).andIsOk

    val revision = activityUtil.getLastRevision()
    assertThat(revision).isNotNull
    assertThat(revision!!.type).isEqualTo(ActivityType.QA_ISSUE_IGNORE)
    val modifiedEntity =
      revision.modifiedEntities.find { it.entityClass == TranslationQaIssue::class.simpleName }
    assertThat(modifiedEntity).isNotNull
    assertThat(modifiedEntity!!.modifications["state"]).isNotNull
  }

  @Test
  fun `unignore by id creates activity log entry`() {
    qa.runChecksAndPersist(testData.frTranslation)
    val issue = qa.getPersistedIssues(testData.frTranslation).first()
    qa.ignoreIssue(issue)

    performAuthPut(
      "$translationUrl/qa-issues/${issue.id}/unignore",
      null,
    ).andIsOk

    val revision = activityUtil.getLastRevision()
    assertThat(revision).isNotNull
    assertThat(revision!!.type).isEqualTo(ActivityType.QA_ISSUE_UNIGNORE)
    val modifiedEntity =
      revision.modifiedEntities.find { it.entityClass == TranslationQaIssue::class.simpleName }
    assertThat(modifiedEntity).isNotNull
    assertThat(modifiedEntity!!.modifications["state"]).isNotNull
  }

  @Test
  fun `suppress by params creates activity log entry`() {
    val request = virtualCaseMismatchRequest()

    performAuthPost(
      "$translationUrl/qa-issues/suppressions",
      request,
    ).andIsOk

    val revision = activityUtil.getLastRevision()
    assertThat(revision).isNotNull
    assertThat(revision!!.type).isEqualTo(ActivityType.QA_ISSUE_IGNORE)
    val modifiedEntity =
      revision.modifiedEntities.find { it.entityClass == TranslationQaIssue::class.simpleName }
    assertThat(modifiedEntity).isNotNull
  }

  @Test
  fun `unsuppress virtual issue creates activity log entry`() {
    val request = virtualCaseMismatchRequest()

    // Create virtual issue
    performAuthPost(
      "$translationUrl/qa-issues/suppressions",
      request,
    ).andIsOk

    // Remove suppression
    performAuthDelete(
      "$translationUrl/qa-issues/suppressions",
      request,
    ).andIsOk

    val revision = activityUtil.getLastRevision()
    assertThat(revision).isNotNull
    assertThat(revision!!.type).isEqualTo(ActivityType.QA_ISSUE_UNIGNORE)
  }

  @Test
  fun `batch QA recalculation does not create visible activity`() {
    val baselineRevisionId = activityUtil.getLastRevision()?.id ?: 0L

    qa.runChecksAndPersist(testData.frTranslation)

    val newRevisions = activityUtil.findRevisionsAfter(baselineRevisionId)
    assertThat(newRevisions)
      .withFailMessage(
        "runChecksAndPersist must not create user-visible activity revisions, but produced: %s",
        newRevisions.map { it.id to it.type },
      ).allSatisfy { revision ->
        assertThat(revision.type).isNotIn(
          ActivityType.QA_ISSUE_IGNORE,
          ActivityType.QA_ISSUE_UNIGNORE,
        )
        assertThat(revision.modifiedEntities.map { it.entityClass })
          .doesNotContain(TranslationQaIssue::class.simpleName)
      }
  }

  @Test
  fun `does not return issues of a language the user cannot view`() {
    qa.runChecksAndPersist(testData.frTranslation)
    userAccount = englishViewer

    performAuthGet("$translationUrl/qa-issues").andIsLanguageNotPermitted()
  }

  @Test
  fun `returns issues of the only language the user can view`() {
    qa.runChecksAndPersist(testData.frTranslation)
    userAccount = frenchViewer

    performAuthGet("$translationUrl/qa-issues").andIsOk.andAssertThatJson {
      node("_embedded.qaIssues").isArray.isNotEmpty
    }
  }

  @Test
  fun `does not ignore an issue of a language the user cannot translate`() {
    qa.runChecksAndPersist(testData.frTranslation)
    val issue = qa.getPersistedIssues(testData.frTranslation).first()
    userAccount = englishTranslator

    performAuthPut("$translationUrl/qa-issues/${issue.id}/ignore", null).andIsLanguageNotPermitted()
    performAuthPost("$translationUrl/qa-issues/suppressions", issue.toRequest()).andIsLanguageNotPermitted()

    assertThat(stateOf(issue)).isEqualTo(QaIssueState.OPEN)
  }

  @Test
  fun `does not unignore an issue of a language the user cannot translate`() {
    qa.runChecksAndPersist(testData.frTranslation)
    val issue = qa.getPersistedIssues(testData.frTranslation).first()
    qa.ignoreIssue(issue)
    userAccount = englishTranslator

    performAuthPut("$translationUrl/qa-issues/${issue.id}/unignore", null).andIsLanguageNotPermitted()
    performAuthDelete("$translationUrl/qa-issues/suppressions", issue.toRequest()).andIsLanguageNotPermitted()

    assertThat(stateOf(issue)).isEqualTo(QaIssueState.IGNORED)
  }

  @Test
  fun `ignores and unignores an issue of the only language the user can translate`() {
    qa.runChecksAndPersist(testData.frTranslation)
    val issue = qa.getPersistedIssues(testData.frTranslation).first()
    userAccount = frenchTranslator

    performAuthPut("$translationUrl/qa-issues/${issue.id}/ignore", null).andIsOk
    assertThat(stateOf(issue)).isEqualTo(QaIssueState.IGNORED)
    performAuthPut("$translationUrl/qa-issues/${issue.id}/unignore", null).andIsOk
    assertThat(stateOf(issue)).isEqualTo(QaIssueState.OPEN)
    performAuthPost("$translationUrl/qa-issues/suppressions", issue.toRequest()).andIsOk
    assertThat(stateOf(issue)).isEqualTo(QaIssueState.IGNORED)
    performAuthDelete("$translationUrl/qa-issues/suppressions", issue.toRequest()).andIsOk
    assertThat(stateOf(issue)).isEqualTo(QaIssueState.OPEN)
  }

  @Test
  fun `ignores an issue of a language the user cannot translate when assigned to its translate task`() {
    val issue = qa.getPersistedIssues(testData.keyWithIssuesFrTranslation).first()
    userAccount = frenchTaskAssignee

    performAuthPut(
      "/v2/projects/${testData.project.id}/translations/${testData.keyWithIssuesFrTranslation.id}" +
        "/qa-issues/${issue.id}/ignore",
      null,
    ).andIsOk

    assertThat(stateOf(issue)).isEqualTo(QaIssueState.IGNORED)
  }

  private fun ResultActions.andIsLanguageNotPermitted() =
    andIsForbidden.andHasErrorMessage(Message.LANGUAGE_NOT_PERMITTED)

  private fun stateOf(issue: TranslationQaIssue) = qaIssueRepository.findById(issue.id).get().state

  private fun TranslationQaIssue.toRequest() =
    QaCheckIssueIgnoreRequest(
      type = type,
      message = message,
      replacement = replacement,
      positionStart = positionStart,
      positionEnd = positionEnd,
    )

  private fun virtualCaseMismatchRequest() =
    QaCheckIssueIgnoreRequest(
      type = QaCheckType.CHARACTER_CASE_MISMATCH,
      message = QaIssueMessage.QA_CASE_CAPITALIZE,
      replacement = null,
      positionStart = 0,
      positionEnd = 5,
    )
}
