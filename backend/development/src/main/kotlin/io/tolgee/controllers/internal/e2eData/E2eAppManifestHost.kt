package io.tolgee.controllers.internal.e2eData

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import jakarta.annotation.PreDestroy
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Component
import java.net.InetSocketAddress
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList

/** Real HTTP host for app traffic cy.intercept cannot reach (backend-side fetches, cross-origin iframe). */
@Component
class E2eAppManifestHost(
  /**
   * Fixed and bound on all interfaces, and advertised as `localhost:<port>`, so the same URL works
   * for the backend inside the dockerized e2e container and for the browser on the host; the port
   * must stay published in e2e/docker-compose.yml.
   */
  @Value("\${tolgee.internal.e2e-app-host-port:8203}")
  private val port: Int,
) {
  private class Entry(
    val manifest: String,
    val lifecycleStatus: Int,
  )

  data class HostedManifest(
    val manifestUrl: String,
  )

  private val entries = ConcurrentHashMap<String, Entry>()
  private val pages = ConcurrentHashMap<String, String>()
  private val messages = ConcurrentHashMap<String, CopyOnWriteArrayList<String>>()

  private val serverDelegate =
    lazy {
      HttpServer.create(InetSocketAddress("0.0.0.0", port), 0).apply {
        createContext("/") { exchange -> handle(exchange) }
        start()
      }
    }

  private val server: HttpServer by serverDelegate

  val host: String get() = "http://localhost:${server.address.port}"

  fun baseUrlFor(key: String) = "$host/$key"

  fun manifestUrlFor(key: String) = "${baseUrlFor(key)}/manifest.json"

  fun pageEntryFor(key: String) = "/$key/page"

  fun put(
    key: String,
    manifestTemplate: String,
    lifecycleStatus: Int,
  ): HostedManifest {
    entries[key] = Entry(manifestTemplate.replace(HOST_PLACEHOLDER, host), lifecycleStatus)
    return HostedManifest(manifestUrl = manifestUrlFor(key))
  }

  fun putPage(
    key: String,
    html: String,
  ) {
    pages[key] = html
  }

  fun messagesFor(key: String): List<String> = messages[key] ?: emptyList()

  fun reset() {
    entries.clear()
    pages.clear()
    messages.clear()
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
      val key = segments.firstOrNull() ?: return respond(exchange, 404, "not found")
      when (segments.drop(1).joinToString("/")) {
        "manifest.json" -> respondManifest(exchange, key)
        "tolgee/lifecycle" -> respondLifecycle(exchange, key)
        "page" -> respond(exchange, 200, pages[key] ?: DEFAULT_APP_PAGE_HTML, "text/html")
        "report" -> recordMessage(exchange, key)
        else -> respond(exchange, 404, "not found")
      }
    } finally {
      exchange.close()
    }
  }

  private fun respondManifest(
    exchange: HttpExchange,
    key: String,
  ) {
    val entry = entries[key] ?: return respond(exchange, 404, "not found")
    respond(exchange, 200, entry.manifest)
  }

  private fun respondLifecycle(
    exchange: HttpExchange,
    key: String,
  ) {
    val entry = entries[key] ?: return respond(exchange, 404, "not found")
    respond(exchange, entry.lifecycleStatus, "{}")
  }

  private fun recordMessage(
    exchange: HttpExchange,
    key: String,
  ) {
    messages
      .computeIfAbsent(key) { CopyOnWriteArrayList() }
      .add(exchange.requestBody.readBytes().toString(Charsets.UTF_8))
    respond(exchange, 200, "{}")
  }

  private fun respond(
    exchange: HttpExchange,
    status: Int,
    body: String,
    contentType: String = "application/json",
  ) {
    val bytes = body.toByteArray(Charsets.UTF_8)
    exchange.responseHeaders.add("Content-Type", contentType)
    exchange.sendResponseHeaders(status, bytes.size.toLong())
    exchange.responseBody.write(bytes)
  }

  companion object {
    const val HOST_PLACEHOLDER = "{{host}}"

    // Fallback when a spec supplies no page; the canonical source is e2e/cypress/common/projectApps.ts.
    private val DEFAULT_APP_PAGE_HTML =
      """
      <!doctype html>
      <html>
      <body>
      <p>e2e app dashboard page</p>
      <script>
        window.addEventListener('message', (event) => {
          const data = event.data;
          if (!data || typeof data.type !== 'string' || !data.type.startsWith('tolgee-app:')) {
            return;
          }
          const { token, ...rest } = data;
          fetch('report', {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ ...rest, tokenPresent: Boolean(token) }),
          });
        });
        window.parent.postMessage({ type: 'tolgee-app:ready' }, '*');
      </script>
      </body>
      </html>
      """.trimIndent()
  }
}
