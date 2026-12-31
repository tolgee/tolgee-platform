package io.tolgee.websocket

import io.tolgee.testing.assert
import org.junit.jupiter.api.Test
import org.mockito.kotlin.mock
import org.springframework.messaging.Message
import org.springframework.messaging.MessageChannel
import org.springframework.messaging.simp.SimpMessageHeaderAccessor
import org.springframework.messaging.support.MessageBuilder
import org.springframework.web.socket.CloseStatus
import org.springframework.web.socket.messaging.SessionDisconnectEvent
import tools.jackson.module.kotlin.jacksonObjectMapper

class WebsocketLanguageFilterTest {
  private val filter = WebsocketLanguageFilter(jacksonObjectMapper())
  private val channel = mock<MessageChannel>()

  @Test
  fun `recipients with the same languages share one payload`() {
    remember("first", "en")
    remember("second", "en")
    val message = published(items(ENGLISH, GERMAN))

    val payload = deliveredTo("first", message)

    payload!!.decodeToString().assert.isEqualTo(items(ENGLISH))
    deliveredTo("second", message).assert.isSameAs(payload)
  }

  @Test
  fun `recipients with different languages receive their own items of one event`() {
    remember("english", "en")
    remember("german", "de")
    val message = published(items(ENGLISH, GERMAN))

    deliveredTo("english", message)!!.decodeToString().assert.isEqualTo(items(ENGLISH))
    deliveredTo("german", message)!!.decodeToString().assert.isEqualTo(items(GERMAN))
  }

  @Test
  fun `an event of viewable languages only is delivered untouched`() {
    remember("session", "en")
    val message = published(items(ENGLISH))

    deliveredTo("session", message).assert.isSameAs(message.payload)
  }

  @Test
  fun `an event is withheld when nothing viewable is left`() {
    remember("session", "en")

    deliveredTo("session", published(items(GERMAN))).assert.isNull()
    deliveredTo("session", published(translationChanges(keys = "", GERMAN_TRANSLATION))).assert.isNull()
  }

  @Test
  fun `key changes are delivered without unviewable translations`() {
    remember("session", "en")

    val payload = deliveredTo("session", published(translationChanges(keys = """{"id":1}""", GERMAN_TRANSLATION)))

    payload!!.decodeToString().assert.isEqualTo(translationChanges(keys = """{"id":1}"""))
  }

  @Test
  fun `data without a language is withheld`() {
    remember("session", "en")

    deliveredTo("session", published("""{"data":"text"}""")).assert.isNull()
    deliveredTo("session", published("""{"data":{"text":"text"}}""")).assert.isNull()
    deliveredTo("session", published(items("""{"text":"text"}"""))).assert.isNull()
  }

  @Test
  fun `a session without remembered languages receives nothing`() {
    remember("connected", "en")
    remember("disconnected", "en")
    val disconnect = MessageBuilder.createMessage(ByteArray(0), SimpMessageHeaderAccessor.create().messageHeaders)
    filter.onDisconnect(SessionDisconnectEvent(this, disconnect, "disconnected", CloseStatus.NORMAL))
    val message = published(items(ENGLISH))

    deliveredTo("disconnected", message).assert.isNull()
    deliveredTo("connected", message).assert.isNotNull()
  }

  private fun remember(
    sessionId: String,
    vararg tags: String,
  ) = filter.remember(sessionId, DESTINATION, ViewableLanguages.Only(tags.toSet()))

  private fun published(json: String): Message<*> {
    val accessor = SimpMessageHeaderAccessor.create()
    accessor.destination = DESTINATION
    val message = MessageBuilder.createMessage(json.toByteArray(), accessor.messageHeaders)
    return filter.sharedPayloadsAttacher.preSend(message, channel)!!
  }

  private fun deliveredTo(
    sessionId: String,
    message: Message<*>,
  ): ByteArray? {
    val outbound = MessageBuilder.fromMessage(message).setHeader(SESSION_ID, sessionId).build()
    return filter.unviewableLanguagesRemover.preSend(outbound, channel)?.payload as ByteArray?
  }

  private companion object {
    const val ENGLISH = """{"languageTag":"en"}"""
    const val GERMAN = """{"languageTag":"de"}"""
    const val GERMAN_TRANSLATION = """{"relations":{"language":{"data":{"tag":"de"}}}}"""
    const val SESSION_ID = SimpMessageHeaderAccessor.SESSION_ID_HEADER
    val DESTINATION = WebsocketEventType.TRANSLATION_DATA_MODIFIED.projectDestinationFor(1)

    fun items(vararg items: String) = """{"data":[${items.joinToString(",")}]}"""

    fun translationChanges(
      keys: String,
      vararg translations: String,
    ) = """{"data":{"keys":[$keys],"translations":[${translations.joinToString(",")}]}}"""
  }
}
