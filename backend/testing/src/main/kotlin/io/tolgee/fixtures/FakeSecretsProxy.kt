package io.tolgee.fixtures

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import java.net.InetAddress
import java.net.InetSocketAddress
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList

class FakeSecretsProxy : AutoCloseable {
  data class RecordedRequest(
    val method: String,
    val path: String,
    val query: String?,
    val headers: Map<String, String>,
    val body: String,
  )

  private class Answer(
    val status: Int,
    val body: String,
    val headers: Map<String, String>,
  )

  private val answers = ConcurrentHashMap<String, Answer>()
  private val recorded = CopyOnWriteArrayList<RecordedRequest>()
  private val overrides = CopyOnWriteArrayList<Triple<String, String, Answer>>()

  val requests: List<RecordedRequest> get() = recorded

  private val server =
    HttpServer.create(InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0).apply {
      createContext("/") { handle(it) }
      start()
    }

  init {
    reset()
  }

  fun reset() {
    recorded.clear()
    answers.clear()
    overrides.clear()
    respond(
      "/deepl/v2/translate",
      200,
      """{"translations":[{"detected_source_language":"EN","text":"Translated with DeepL"}]}""",
    )
    respond(
      "/azure-translate/translate",
      200,
      """[{"translations":[{"text":"Translated with Azure","to":"de"}]}]""",
    )
    respond(
      "/google-translate/language/translate/v2",
      200,
      """{"data":{"translations":[{"translatedText":"Translated with Google"}]}}""",
    )
    respond(
      "/aws-translate/",
      200,
      """{"TranslatedText":"Translated with AWS","SourceLanguageCode":"en","TargetLanguageCode":"de"}""",
      mapOf("Content-Type" to "application/x-amz-json-1.1"),
    )
  }

  fun url(): String = "http://127.0.0.1:${server.address.port}"

  fun respond(
    path: String,
    status: Int,
    body: String,
    headers: Map<String, String> = emptyMap(),
  ) {
    answers[path] = Answer(status, body, mapOf("Content-Type" to "application/json") + headers)
  }

  fun respondIfHeaderContains(
    path: String,
    headerValue: String,
    status: Int,
    body: String,
  ) {
    overrides.add(Triple(path, headerValue, Answer(status, body, mapOf("Content-Type" to "application/json"))))
  }

  private fun handle(exchange: HttpExchange) {
    val body = exchange.requestBody.readBytes().toString(Charsets.UTF_8)
    val path = exchange.requestURI.rawPath
    val request =
      RecordedRequest(
        exchange.requestMethod,
        path,
        exchange.requestURI.rawQuery,
        exchange.requestHeaders.entries
          .associate { it.key.lowercase() to it.value.joinToString(",") },
        body,
      )
    recorded.add(request)
    val headerValues = request.headers.values
    val answer =
      overrides.firstOrNull { (p, needle, _) -> p == path && headerValues.any { it.contains(needle) } }?.third
        ?: answers[path]
        ?: Answer(404, "", emptyMap())
    answer.headers.forEach { exchange.responseHeaders.add(it.key, it.value) }
    val bytes = answer.body.toByteArray()
    exchange.sendResponseHeaders(answer.status, if (bytes.isEmpty()) -1 else bytes.size.toLong())
    if (bytes.isNotEmpty()) exchange.responseBody.use { it.write(bytes) }
    exchange.close()
  }

  override fun close() = server.stop(0)
}
