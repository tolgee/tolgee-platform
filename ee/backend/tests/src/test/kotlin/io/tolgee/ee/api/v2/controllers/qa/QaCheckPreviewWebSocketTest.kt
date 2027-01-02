package io.tolgee.ee.api.v2.controllers.qa

import io.tolgee.constants.Feature
import io.tolgee.ee.component.PublicEnabledFeaturesProvider
import io.tolgee.ee.development.QaTestData
import io.tolgee.ee.utils.QaTestUtil
import io.tolgee.model.UserAccount
import io.tolgee.model.enums.UserSessionType
import io.tolgee.testing.AuthorizedControllerTest
import io.tolgee.testing.WebsocketTest
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.web.server.LocalServerPort

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@WebsocketTest
class QaCheckPreviewWebSocketTest : AuthorizedControllerTest() {
  @Autowired
  private lateinit var enabledFeaturesProvider: PublicEnabledFeaturesProvider

  @Autowired
  lateinit var qa: QaTestUtil

  @LocalServerPort
  private var port: Int = 0

  lateinit var testData: QaTestData
  lateinit var jwtToken: String
  private lateinit var serverAdmin: UserAccount
  private lateinit var englishViewer: UserAccount
  private lateinit var frenchViewer: UserAccount

  private val wsHelpers = mutableListOf<QaPreviewWebSocketTestHelper>()

  private fun createWs(): QaPreviewWebSocketTestHelper {
    val ws = QaPreviewWebSocketTestHelper(port)
    wsHelpers.add(ws)
    return ws
  }

  @BeforeEach
  fun setup() {
    enabledFeaturesProvider.forceEnabled = setOf(Feature.QA_CHECKS)
    testData = QaTestData()
    serverAdmin = testData.addServerAdmin()
    englishViewer = testData.addMemberViewingOnly(testData.englishLanguage)
    frenchViewer = testData.addMemberViewingOnly(testData.frenchLanguage)
    testDataService.saveTestData(testData.root)
    qa.testData = testData
    userAccount = testData.user
    jwtToken = jwtService.emitToken(testData.user.id, type = UserSessionType.TEST)
  }

  @AfterEach
  fun cleanup() {
    tolgeeProperties.authentication.adminAccess.allowedIps = listOf()
    wsHelpers.forEach { it.close() }
    wsHelpers.clear()
    testDataService.cleanTestData(testData.root)
    userAccount = null
    enabledFeaturesProvider.forceEnabled = null
  }

  @Test
  fun `returns empty translation issue for blank text`() {
    val ws = createWs()
    ws.connect()
    ws.sendInit(jwtToken, testData.project.id, null, "en")
    ws.sendText("")
    ws.waitForDone()

    val issues = ws.collectAllIssues()
    assertThat(issues).hasSize(1)
    assertThat(issues[0]["type"]).isEqualTo("EMPTY_TRANSLATION")
    assertThat(issues[0]["message"]).isEqualTo("qa_empty_translation")
    assertThat(issues[0]["positionStart"]).isNull()
    assertThat(issues[0]["positionEnd"]).isNull()
  }

  @Test
  fun `returns no issues for non-empty text`() {
    val ws = createWs()
    ws.connect()
    ws.sendInit(jwtToken, testData.project.id, null, "en")
    ws.sendText("Hello world")
    ws.waitForDone()

    val issues = ws.collectAllIssues()
    assertThat(issues).isEmpty()
  }

  @Test
  fun `closes connection with invalid token`() {
    val ws = createWs()
    ws.connect()
    ws.sendInit("invalid-token", testData.project.id, null, "en")
    ws.waitForClose()

    val error = ws.getError()
    assertThat(error).isNotNull
    assertThat(error!!["type"]).isEqualTo("error")
  }

  @Test
  fun `refuses an impersonation token from an address which is not allowed`() {
    val token =
      jwtService.emitToken(
        testData.user.id,
        type = UserSessionType.TEST,
        actingAsUserAccountId = serverAdmin.id,
      )
    tolgeeProperties.authentication.adminAccess.allowedIps = listOf("127.0.0.1", "::1")
    val allowedWs = createWs()
    allowedWs.connect()
    allowedWs.sendInit(token, testData.project.id, null, "en")
    allowedWs.sendText("")
    allowedWs.waitForDone()

    tolgeeProperties.authentication.adminAccess.allowedIps = listOf("203.0.113.7")
    val blockedWs = createWs()
    blockedWs.connect()
    blockedWs.sendInit(token, testData.project.id, null, "en")
    blockedWs.waitForClose()
    assertThat(blockedWs.getError()!!["type"]).isEqualTo("error")
  }

  @Test
  fun `returns comparison issues when base translation exists`() {
    val ws = createWs()
    ws.connect()
    ws.sendInit(jwtToken, testData.project.id, testData.testKey.id, "fr")
    ws.sendText("bonjour monde")
    ws.waitForDone()

    val issues = ws.collectAllIssues()
    assertThat(issues).isNotEmpty

    val types = issues.map { it["type"] }
    assertThat(types).contains("CHARACTER_CASE_MISMATCH")
    assertThat(types).contains("PUNCTUATION_MISMATCH")

    val caseIssue = issues.first { it["type"] == "CHARACTER_CASE_MISMATCH" }
    assertThat(caseIssue["message"]).isEqualTo("qa_case_capitalize")

    val punctuationIssue = issues.first { it["type"] == "PUNCTUATION_MISMATCH" }
    assertThat(punctuationIssue["message"]).isEqualTo("qa_punctuation_add")
  }

  @Test
  fun `returns no comparison issues when keyId is absent`() {
    val ws = createWs()
    ws.connect()
    ws.sendInit(jwtToken, testData.project.id, null, "fr")
    ws.sendText("bonjour monde")
    ws.waitForDone()

    val issues = ws.collectAllIssues()
    assertThat(issues).isEmpty()
  }

  @Test
  fun `returns params in result for punctuation check`() {
    val ws = createWs()
    ws.connect()
    ws.sendInit(jwtToken, testData.project.id, testData.testKey.id, "fr")
    ws.sendText("Bonjour monde")
    ws.waitForDone()

    val issues = ws.collectAllIssues()
    val punctuationIssue = issues.first { it["type"] == "PUNCTUATION_MISMATCH" }

    @Suppress("UNCHECKED_CAST")
    val params = punctuationIssue["params"] as Map<String, String>
    assertThat(params["punctuation"]).isEqualTo(".")
  }

  @Test
  fun `returns no missing numbers when neither text has numbers`() {
    val ws = createWs()
    ws.connect()
    ws.sendInit(jwtToken, testData.project.id, testData.testKey.id, "fr")
    ws.sendText("Bonjour monde.")
    ws.waitForDone()

    // Both "Hello world." and "Bonjour monde." — matching case, matching punctuation, no numbers
    val issues = ws.collectAllIssues()
    assertThat(issues).isEmpty()
  }

  @Test
  fun `preview includes state from persisted issues`() {
    // Persist QA issues for the French translation
    qa.runChecksAndPersist(testData.frTranslation)

    // Ignore one issue
    val issueToIgnore = qa.getPersistedIssues(testData.frTranslation).first()
    qa.ignoreIssue(issueToIgnore)

    // Preview the same text — should include state status
    val ws = createWs()
    ws.connect()
    ws.sendInit(jwtToken, testData.project.id, testData.testKey.id, "fr")
    ws.sendText("bonjour monde")
    ws.waitForDone()

    val issues = ws.collectAllIssues()
    assertThat(issues).isNotEmpty

    val states = issues.map { it["state"] }
    assertThat(states).contains("IGNORED")
    assertThat(states).contains("OPEN")
  }

  @Test
  fun `preview without persisted issues has default state value`() {
    val ws = createWs()
    ws.connect()
    ws.sendInit(jwtToken, testData.project.id, null, "en")
    ws.sendText("")
    ws.waitForDone()

    val issues = ws.collectAllIssues()
    assertThat(issues).hasSize(1)
    assertThat(issues[0]["state"]).isEqualTo("OPEN")
  }

  @Test
  fun `sends results per check type`() {
    val ws = createWs()
    ws.connect()
    ws.sendInit(jwtToken, testData.project.id, testData.testKey.id, "fr")
    ws.sendText("bonjour monde")
    ws.waitForDone()

    val resultMessages = ws.collectResults()
    // Each result message should have a distinct checkType
    val checkTypes = resultMessages.map { it["checkType"] }
    assertThat(checkTypes).doesNotHaveDuplicates()

    // All messages should have a "result" type
    assertThat(resultMessages).allSatisfy {
      assertThat(it["type"]).isEqualTo("result")
      assertThat(it["checkType"]).isNotNull
      assertThat(it["issues"]).isNotNull
    }

    // "done" should be the last received message
    val allMessages = ws.receivedMessages.toList()
    assertThat(allMessages.last()["type"]).isEqualTo("done")
  }

  @Test
  fun `rejects keyId from different project`() {
    val ws = createWs()
    ws.connect()
    // Attempt to use a key from otherProject while authenticating against our project
    ws.sendInit(jwtToken, testData.project.id, testData.otherProjectKey.id, "en")
    ws.waitForClose()

    val error = ws.getError()
    assertThat(error).isNotNull
    assertThat(error!!["type"]).isEqualTo("error")
    assertThat(error["message"] as String).contains("not found")
    assertThat(ws.closeStatus?.code).isEqualTo(1008)
  }

  @Test
  fun `handles multiple text updates on same connection`() {
    val ws = createWs()
    ws.connect()
    ws.sendInit(jwtToken, testData.project.id, null, "en")

    // First text — has issues
    ws.sendText("")
    ws.waitForDone()
    val firstIssues = ws.collectAllIssues()
    assertThat(firstIssues).hasSize(1)
    assertThat(firstIssues[0]["type"]).isEqualTo("EMPTY_TRANSLATION")

    // Clear and send second text — no issues
    ws.receivedMessages.clear()
    ws.sendText("Hello world")
    ws.waitForDone()
    val secondIssues = ws.collectAllIssues()
    assertThat(secondIssues).isEmpty()
  }

  @Test
  fun `refuses a language the user cannot view`() {
    assertThat(previewIssueTypes(tokenOf(englishViewer), "en", text = "")).contains("EMPTY_TRANSLATION")

    val ws = createWs()
    ws.connect()
    ws.sendInit(tokenOf(englishViewer), testData.project.id, testData.testKey.id, "fr")
    ws.waitForClose()

    assertThat(ws.getError()).isNotNull
    assertThat(ws.closeStatus?.code).isEqualTo(1008)
  }

  @Test
  fun `does not compare with a base text the user cannot view`() {
    assertThat(previewIssueTypes(jwtToken, "fr", text = "Bonjour monde")).contains("PUNCTUATION_MISMATCH")
    assertThat(previewIssueTypes(tokenOf(frenchViewer), "fr", text = "Bonjour monde")).isEmpty()
  }

  @Test
  fun `does not compare with a hidden base text when the language does not exist`() {
    assertThat(previewIssueTypes(jwtToken, "xx", text = "Bonjour monde")).contains("PUNCTUATION_MISMATCH")
    assertThat(previewIssueTypes(tokenOf(frenchViewer), "xx", text = "Bonjour monde")).isEmpty()
  }

  private fun previewIssueTypes(
    token: String,
    languageTag: String,
    text: String,
  ): List<Any?> {
    val ws = createWs()
    ws.connect()
    ws.sendInit(token, testData.project.id, testData.testKey.id, languageTag)
    ws.sendText(text)
    ws.waitForDone()
    return ws.collectAllIssues().map { it["type"] }
  }

  private fun tokenOf(user: UserAccount) = jwtService.emitToken(user.id, type = UserSessionType.TEST)
}
