package io.tolgee.fixtures

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import java.net.InetAddress
import java.net.InetSocketAddress
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import java.util.zip.GZIPInputStream

class FakeSecretsProxy(
  private val enforceRoutes: Boolean = true,
) : AutoCloseable {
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
    val body = readBody(exchange)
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
      routeTableRejection(request)?.takeIf { enforceRoutes }
        ?: overrides.firstOrNull { (p, needle, _) -> p == path && headerValues.any { it.contains(needle) } }?.third
        ?: answers[path]
        ?: Answer(404, "", emptyMap())
    answer.headers.forEach { exchange.responseHeaders.add(it.key, it.value) }
    val bytes = answer.body.toByteArray()
    if (bytes.isEmpty()) {
      exchange.sendResponseHeaders(answer.status, -1)
      exchange.close()
      return
    }
    exchange.sendResponseHeaders(answer.status, bytes.size.toLong())
    exchange.responseBody.use { it.write(bytes) }
    exchange.close()
  }

  private fun readBody(exchange: HttpExchange): String {
    if (exchange.requestHeaders.getFirst("Content-Encoding") == "gzip") {
      return GZIPInputStream(exchange.requestBody).readBytes().toString(Charsets.UTF_8)
    }
    return exchange.requestBody.readBytes().toString(Charsets.UTF_8)
  }

  private fun routeTableRejection(request: RecordedRequest): Answer? {
    val route = ROUTES.firstOrNull { it.path.matches(request.path) }
    val override = request.headers["x-http-method-override"]
    val methodAllowed =
      when {
        route == null -> false
        !route.getWithOverride -> request.method == "POST"
        override == null -> request.method == "GET"
        else -> override.equals("GET", ignoreCase = true) && request.method in setOf("GET", "POST")
      }
    if (route == null || !methodAllowed) return Answer(404, """{"error":"secrets-proxy: not found"}""", JSON)
    val params = request.query?.split("&")?.map { it.substringBefore("=") } ?: emptyList()
    if (params.any { it !in route.query } || params.size != params.toSet().size) {
      return Answer(400, """{"error":"secrets-proxy: bad request"}""", JSON)
    }
    if (route.keyNameHeader != null && request.headers[route.keyNameHeader] == null) {
      return Answer(401, """{"error":"secrets-proxy: unknown key name"}""", JSON)
    }
    return null
  }

  private class Route(
    val path: Regex,
    val query: Set<String> = emptySet(),
    val keyNameHeader: String? = null,
    val getWithOverride: Boolean = false,
  )

  override fun close() = server.stop(0)

  companion object {
    private val JSON = mapOf("Content-Type" to "application/json")
    private const val NAME = "[A-Za-z0-9_-][A-Za-z0-9._-]*"

    /** Mirrors the route table in secrets-proxy/src/routes.rs; keep the two in step. */
    private val ROUTES =
      listOf(
        Route(Regex("/openai/v1/chat/completions"), keyNameHeader = "authorization"),
        Route(Regex("/anthropic/v1/messages"), keyNameHeader = "x-api-key"),
        Route(Regex("/google-ai/v1beta/models/$NAME:generateContent"), keyNameHeader = "x-goog-api-key"),
        Route(
          Regex("/azure-openai/openai/deployments/$NAME/chat/completions"),
          setOf("api-version"),
          keyNameHeader = "api-key",
        ),
        Route(Regex("/deepl/v2/translate")),
        Route(
          Regex("/google-translate/language/translate/v2"),
          setOf("format", "q", "source", "target"),
          getWithOverride = true,
        ),
        Route(Regex("/azure-translate/translate"), setOf("api-version", "from", "to", "textType")),
        Route(Regex("/aws-translate/?")),
        Route(Regex("/auth-check")),
      )
  }
}
