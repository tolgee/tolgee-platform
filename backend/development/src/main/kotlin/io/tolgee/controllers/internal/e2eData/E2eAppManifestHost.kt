package io.tolgee.controllers.internal.e2eData

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import jakarta.annotation.PreDestroy
import org.springframework.stereotype.Component
import java.net.InetSocketAddress
import java.util.concurrent.ConcurrentHashMap

/**
 * Serves app manifests, lifecycle-delivery responses and a dashboard page over real HTTP, because
 * the backend JVM fetches the manifests itself and the dashboard iframe needs a non-Tolgee origin —
 * both out of `cy.intercept`'s reach.
 */
@Component
class E2eAppManifestHost {
  private class Entry(
    val manifest: String,
    val lifecycleStatus: Int,
  )

  data class HostedManifest(
    val manifestUrl: String,
  )

  private val entries = ConcurrentHashMap<String, Entry>()
  private val initReports = ConcurrentHashMap<String, String>()

  private val serverDelegate =
    lazy {
      HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply {
        createContext("/") { exchange -> handle(exchange) }
        start()
      }
    }

  private val server: HttpServer by serverDelegate

  val host: String get() = "http://127.0.0.1:${server.address.port}"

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

  fun initReportFor(key: String): String? = initReports[key]

  fun reset() {
    entries.clear()
    initReports.clear()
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
        "page" -> respond(exchange, 200, DASHBOARD_PAGE_HTML, "text/html")
        "report" -> recordInitReport(exchange, key)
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

  private fun recordInitReport(
    exchange: HttpExchange,
    key: String,
  ) {
    initReports[key] = exchange.requestBody.readBytes().toString(Charsets.UTF_8)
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

    /**
     * Implements the app side of the iframe protocol (see webapp's useAppIframe): posts
     * `tolgee-app:ready`, and reports the received `tolgee-app:init` back to this host over HTTP,
     * where the spec can read it — Cypress cannot look inside a cross-origin iframe.
     */
    private val DASHBOARD_PAGE_HTML =
      """
      <!doctype html>
      <html>
      <body>
      <p>e2e app dashboard page</p>
      <script>
        window.addEventListener('message', (event) => {
          const data = event.data;
          if (!data || data.type !== 'tolgee-app:init') return;
          fetch('report', {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({
              tokenPresent: Boolean(data.token),
              protocolVersion: data.protocolVersion,
              projectId: data.projectId,
              organizationId: data.organizationId,
            }),
          });
        });
        window.parent.postMessage({ type: 'tolgee-app:ready' }, '*');
      </script>
      </body>
      </html>
      """.trimIndent()
  }
}
