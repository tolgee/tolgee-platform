package io.tolgee.controllers.internal.e2eData

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import java.net.InetSocketAddress
import java.util.concurrent.ConcurrentHashMap

/**
 * Serves app manifests over real HTTP for e2e tests. The register flow's manifest fetch and the
 * lifecycle credential deliveries are made by the backend JVM itself, so `cy.intercept` cannot
 * stand in for the app host — only a listening socket can.
 */
class E2eAppManifestHost {
  private class Entry(
    val manifest: String,
    val lifecycleStatus: Int,
  )

  data class HostedManifest(
    val host: String,
    val baseUrl: String,
    val manifestUrl: String,
  )

  private val entries = ConcurrentHashMap<String, Entry>()

  private val server: HttpServer by lazy {
    HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply {
      createContext("/") { exchange -> handle(exchange) }
      start()
    }
  }

  private val host: String get() = "http://127.0.0.1:${server.address.port}"

  /**
   * Hosts [manifestTemplate] at `<host>/<key>/manifest.json`, replacing any `{{host}}` placeholder
   * with the server's base URL so the manifest can reference its own origin. Lifecycle deliveries
   * to `<host>/<key>/tolgee/lifecycle` are answered with [lifecycleStatus]. Re-putting a key
   * replaces its entry.
   */
  fun put(
    key: String,
    manifestTemplate: String,
    lifecycleStatus: Int,
  ): HostedManifest {
    entries[key] = Entry(manifestTemplate.replace("{{host}}", host), lifecycleStatus)
    return HostedManifest(
      host = host,
      baseUrl = "$host/$key",
      manifestUrl = "$host/$key/manifest.json",
    )
  }

  fun reset() {
    entries.clear()
  }

  private fun handle(exchange: HttpExchange) {
    try {
      val segments =
        exchange.requestURI.path
          .trim('/')
          .split("/")
      val entry = entries[segments.firstOrNull()] ?: return respond(exchange, 404, "not found")
      when (segments.drop(1).joinToString("/")) {
        "manifest.json" -> respond(exchange, 200, entry.manifest)
        "tolgee/lifecycle" -> respond(exchange, entry.lifecycleStatus, "{}")
        else -> respond(exchange, 404, "not found")
      }
    } finally {
      exchange.close()
    }
  }

  private fun respond(
    exchange: HttpExchange,
    status: Int,
    body: String,
  ) {
    val bytes = body.toByteArray(Charsets.UTF_8)
    exchange.responseHeaders.add("Content-Type", "application/json")
    exchange.sendResponseHeaders(status, bytes.size.toLong())
    exchange.responseBody.write(bytes)
  }
}
