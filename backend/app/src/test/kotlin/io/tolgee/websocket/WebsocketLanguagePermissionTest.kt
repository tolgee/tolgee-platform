package io.tolgee.websocket

import io.tolgee.ProjectAuthControllerTest
import io.tolgee.development.testDataBuilder.data.WebsocketAuthenticationTestData
import io.tolgee.fixtures.andIsCreated
import io.tolgee.fixtures.andIsOk
import io.tolgee.fixtures.waitFor
import io.tolgee.model.UserAccount
import io.tolgee.model.enums.Scope
import io.tolgee.model.enums.UserSessionType
import io.tolgee.testing.WebsocketTest
import io.tolgee.testing.annotations.ProjectJWTAuthTestMethod
import io.tolgee.testing.assert
import io.tolgee.websocket.WebsocketTestHelper.Auth
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.EnumSource
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.web.server.LocalServerPort
import tools.jackson.databind.node.ArrayNode
import tools.jackson.databind.node.ObjectNode

@SpringBootTest(
  properties = [
    "tolgee.websocket.use-redis=false",
  ],
  webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@WebsocketTest
class WebsocketLanguagePermissionTest : ProjectAuthControllerTest("/v2/projects/") {
  lateinit var testData: WebsocketAuthenticationTestData

  @Autowired
  lateinit var websocketEventPublisher: WebsocketEventPublisher

  @LocalServerPort
  private val port: Int? = null

  private val sockets = mutableListOf<WebsocketTestHelper>()

  @BeforeEach
  fun before() {
    testData = WebsocketAuthenticationTestData()
    testData.addGerman()
  }

  @AfterEach
  fun cleanUp() {
    sockets.forEach { it.stop() }
    sockets.clear()
    testDataService.cleanTestData(testData.root)
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `a member limited to a language receives translation changes of that language only`() {
    val member = testData.addMemberViewingOnlyEnglish()
    saveTestData()
    val socket = translationDataSocket(member)

    setTranslations()
    createMarkerKey()

    assertOnlyEnglishReceived(socket)
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `a member who cannot view translations receives key changes only`() {
    val member = testData.addMemberViewingOnlyKeys()
    saveTestData()
    val socket = translationDataSocket(member)

    setTranslations()
    createMarkerKey()

    waitFor(5000) { socket.receivedMessages.size == 2 }
    assertOnlyKeyChangesReceived(socket)
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `an API key without the translations view scope receives key changes only`() {
    testData.addProjectApiKey(API_KEY, scopes = setOf(Scope.KEYS_VIEW))
    saveTestData()
    val socket = translationDataSocket(Auth(apiKey = API_KEY))

    setTranslations()
    createMarkerKey()

    waitFor(5000) { socket.receivedMessages.size == 2 }
    assertOnlyKeyChangesReceived(socket)
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `an API key of a limited member is limited to the same languages`() {
    testData.addProjectApiKey(API_KEY, owner = testData.addMemberViewingOnlyEnglish())
    saveTestData()
    val socket = translationDataSocket(Auth(apiKey = API_KEY))

    setTranslations()
    createMarkerKey()

    assertOnlyEnglishReceived(socket)
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `a filtered event differs only in the translations it contains`() {
    val member = testData.addMemberViewingOnlyEnglish()
    saveTestData()
    val memberSocket = translationDataSocket(member)
    val ownerSocket = translationDataSocket(testData.user)

    setTranslations()

    memberSocket.waitForMessageContaining(ENGLISH_TEXT)
    ownerSocket.waitForMessageContaining(ENGLISH_TEXT)
    val filtered = objectMapper.readTree(memberSocket.receivedMessages.single())
    val whole = objectMapper.readTree(ownerSocket.receivedMessages.single())
    val wholeData = whole.get("data") as ObjectNode
    val german = wholeData.get("translations").single { GERMAN_TEXT in it.toString() }
    (wholeData.get("translations") as ArrayNode).removeIf { it == german }
    filtered.assert.isEqualTo(whole)
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `a change above the limit is collapsed for everyone`() {
    val member = testData.addMemberViewingOnlyEnglish()
    saveTestData()
    val memberSocket = translationDataSocket(member)
    val ownerSocket = translationDataSocket(testData.user)

    importKeys(ActivityWebsocketListener.COLLAPSE_LIMIT)

    listOf(memberSocket, ownerSocket).forEach { socket ->
      socket.waitForMessageContaining("\"dataCollapsed\":true")
      socket.receivedMessages.assert.allMatch { "\"data\":null" in it }
    }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `a server admin receives translation changes of every language`() {
    val admin = testData.addOutsideAdmin()
    saveTestData()
    val adminSocket = translationDataSocket(admin)

    setTranslations()

    adminSocket.waitForMessageContaining(GERMAN_TEXT)
  }

  @ParameterizedTest
  @EnumSource(names = ["QA_ISSUES_UPDATED", "AI_REVIEW_UPDATED"])
  @ProjectJWTAuthTestMethod
  fun `a limited member receives only items of viewable languages`(type: WebsocketEventType) {
    val member = testData.addMemberViewingOnlyEnglish()
    saveTestData()
    val topic = type.projectDestinationFor(testData.project.id)
    val memberSocket = socketFor(authOf(member)).also { it.listen(topic) }
    val ownerSocket = socketFor(authOf(testData.user)).also { it.listen(topic) }
    memberSocket.subscribeBarrierAndAwaitProcessing()
    ownerSocket.subscribeBarrierAndAwaitProcessing()
    val german = mapOf("languageTag" to "de", "text" to GERMAN_TEXT)
    val english = mapOf("languageTag" to "en", "text" to ENGLISH_TEXT)

    websocketEventPublisher(topic, WebsocketEvent(data = listOf(german)))
    websocketEventPublisher(topic, WebsocketEvent(data = listOf(german, english)))

    waitFor(5000) { ownerSocket.receivedMessages.size == 2 }
    ownerSocket.receivedMessages.assert.allMatch { GERMAN_TEXT in it }
    memberSocket.waitForMessageContaining(ENGLISH_TEXT)
    memberSocket.receivedMessages.assert.hasSize(1)
    memberSocket.receivedMessages.assert.noneMatch { GERMAN_TEXT in it }
  }

  private fun assertOnlyEnglishReceived(socket: WebsocketTestHelper) {
    socket.waitForMessageContaining(MARKER_KEY)
    socket.waitForMessageContaining(ENGLISH_TEXT)
    socket.receivedMessages.assert.noneMatch { GERMAN_TEXT in it }
  }

  private fun assertOnlyKeyChangesReceived(socket: WebsocketTestHelper) {
    socket.receivedMessages.map { objectMapper.readTree(it).get("data") }.forEach {
      it.get("keys").assert.isNotEmpty()
      it.get("translations").assert.isEmpty()
    }
  }

  private fun setTranslations() {
    performProjectAuthPost(
      "translations",
      mapOf("key" to "key", "translations" to mapOf("en" to ENGLISH_TEXT, "de" to GERMAN_TEXT)),
    ).andIsOk
  }

  private fun createMarkerKey() {
    performProjectAuthPost("keys", mapOf("name" to MARKER_KEY)).andIsCreated
  }

  private fun importKeys(count: Int) {
    val keys = (1..count).map { mapOf("name" to "key-$it", "translations" to mapOf("de" to GERMAN_TEXT)) }
    performProjectAuthPost("keys/import", mapOf("keys" to keys)).andIsOk
  }

  private fun saveTestData() {
    testDataService.saveTestData(testData.root)
    userAccount = testData.user
    projectSupplier = { testData.project }
  }

  private fun translationDataSocket(user: UserAccount) = translationDataSocket(authOf(user))

  private fun translationDataSocket(auth: Auth): WebsocketTestHelper {
    val socket = socketFor(auth)
    socket.listenForTranslationDataModified()
    socket.subscribeBarrierAndAwaitProcessing()
    return socket
  }

  private fun authOf(user: UserAccount) = Auth(jwtToken = jwtService.emitToken(user.id, type = UserSessionType.TEST))

  private fun socketFor(auth: Auth): WebsocketTestHelper =
    WebsocketTestHelper(port, auth, testData.project.id, testData.user.id).also { sockets.add(it) }

  private fun WebsocketTestHelper.waitForMessageContaining(text: String) {
    waitFor(5000) { receivedMessages.any { text in it } }
  }

  private companion object {
    const val ENGLISH_TEXT = "english secret"
    const val GERMAN_TEXT = "german secret"
    const val API_KEY = "test_api_key_websocket_languages"
    const val MARKER_KEY = "marker-key"
  }
}
