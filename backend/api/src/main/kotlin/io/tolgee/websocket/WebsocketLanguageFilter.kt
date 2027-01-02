package io.tolgee.websocket

import org.springframework.context.event.EventListener
import org.springframework.messaging.Message
import org.springframework.messaging.MessageChannel
import org.springframework.messaging.simp.SimpMessageHeaderAccessor
import org.springframework.messaging.support.ChannelInterceptor
import org.springframework.messaging.support.MessageBuilder
import org.springframework.stereotype.Component
import org.springframework.web.socket.messaging.SessionDisconnectEvent
import tools.jackson.databind.ObjectMapper
import java.util.concurrent.ConcurrentHashMap

/** See "Data of limited languages" in docs/websocket/README.md. */
@Component
class WebsocketLanguageFilter(
  private val objectMapper: ObjectMapper,
) {
  private val languagesByDestinationBySession = ConcurrentHashMap<String, MutableMap<String, ViewableLanguages>>()

  fun remember(
    sessionId: String,
    destination: String,
    languages: ViewableLanguages,
  ) {
    languagesByDestinationBySession.computeIfAbsent(sessionId) { ConcurrentHashMap() }[destination] = languages
  }

  @EventListener
  fun onDisconnect(event: SessionDisconnectEvent) {
    languagesByDestinationBySession.remove(event.sessionId)
  }

  val sharedPayloadsAttacher =
    object : ChannelInterceptor {
      override fun preSend(
        message: Message<*>,
        channel: MessageChannel,
      ): Message<*> {
        val payload = message.payload as? ByteArray ?: return message
        val destination = SimpMessageHeaderAccessor.getDestination(message.headers) ?: return message
        if (!WebsocketEventType.carriesLanguageData(destination)) return message
        val payloads = PayloadsByLanguages(payload, objectMapper)
        return MessageBuilder.fromMessage(message).setHeader(PAYLOADS_BY_LANGUAGES, payloads).build()
      }
    }

  val unviewableLanguagesRemover =
    object : ChannelInterceptor {
      override fun preSend(
        message: Message<*>,
        channel: MessageChannel,
      ): Message<*>? {
        val destination = SimpMessageHeaderAccessor.getDestination(message.headers) ?: return message
        if (!WebsocketEventType.carriesLanguageData(destination)) return message
        val sessionId = SimpMessageHeaderAccessor.getSessionId(message.headers) ?: return null
        return when (val languages = languagesByDestinationBySession[sessionId]?.get(destination)) {
          null -> null
          ViewableLanguages.All -> message
          is ViewableLanguages.Only -> withPayloadFor(languages.tags, message)
        }
      }
    }

  private fun withPayloadFor(
    tags: Set<String>,
    message: Message<*>,
  ): Message<*>? {
    val payloads = message.headers[PAYLOADS_BY_LANGUAGES] as? PayloadsByLanguages ?: return null
    val payload = payloads.payloadFor(tags) ?: return null
    return MessageBuilder.createMessage(payload, message.headers)
  }

  private companion object {
    const val PAYLOADS_BY_LANGUAGES = "io.tolgee.payloadsByLanguages"
  }
}
