package io.tolgee.controllers.internal.e2eData

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import jakarta.annotation.PreDestroy
import org.springframework.stereotype.Component
import java.net.InetSocketAddress
import java.util.concurrent.ConcurrentHashMap

/**
 * Serves app manifests and lifecycle-delivery responses over real HTTP, because the backend JVM
 * makes those requests itself, out of `cy.intercept`'s reach.
 */
@Component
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

  private val serverDelegate =
    lazy {
      HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply {
        createContext("/") { exchange -> handle(exchange) }
        start()
      }
    }

  private val server: HttpServer by serverDelegate

  private val host: String get() = "http://127.0.0.1:${server.address.port}"

  fun put(
    key: String,
    manifestTemplate: String,
    lifecycleStatus: Int,
  ): HostedManifest {
    entries[key] = Entry(manifestTemplate.replace(HOST_PLACEHOLDER, host), lifecycleStatus)
    return HostedManifest(
      host = host,
      baseUrl = "$host/$key",
      manifestUrl = "$host/$key/manifest.json",
    )
  }

  fun reset() {
    entries.clear()
  }

  @PreDestroy
  fun shutdown() {
    if (serverDelegate.isInitialized()) {
      serverDelegate.value.stop(0)
    }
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

  companion object {
    const val HOST_PLACEHOLDER = "{{host}}"
  }
}
