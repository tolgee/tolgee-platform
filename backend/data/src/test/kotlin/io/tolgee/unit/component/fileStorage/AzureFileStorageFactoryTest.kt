package io.tolgee.unit.component.fileStorage

import com.azure.core.http.HttpMethod
import com.azure.core.http.HttpRequest
import com.azure.core.util.Configuration
import com.sun.net.httpserver.HttpServer
import io.tolgee.component.fileStorage.AzureFileStorageFactory
import io.tolgee.configuration.tolgee.TolgeeProperties
import io.tolgee.constants.Message
import io.tolgee.exceptions.BadRequestException
import io.tolgee.exceptions.InvalidConnectionStringException
import io.tolgee.model.contentDelivery.AzureBlobConfig
import io.tolgee.testing.assert
import io.tolgee.util.SsrfSafeRequestFactoryProvider
import io.tolgee.util.UrlSecurity
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertDoesNotThrow
import org.junit.jupiter.api.assertThrows
import org.mockito.kotlin.any
import org.mockito.kotlin.atLeastOnce
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.doThrow
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.SocketTimeoutException
import java.util.concurrent.CompletableFuture
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.TimeUnit

class AzureFileStorageFactoryTest {
  companion object {
    const val BAD_ENDPOINT_CONNECTION_STRING =
      "DefaultEndpointsProtocol=http;AccountName=unit;AccountKey=dGVzdA==;BlobEndpoint=::not-a-url::;"
    const val AZURITE_CONNECTION_STRING =
      "DefaultEndpointsProtocol=http;AccountName=devstoreaccount1;" +
        "AccountKey=Eby8vdM02xNOcqFlqUwJPLlmEtlCDXJ1OUzFT50uSRZ6IFsuFq2UVErCz4I6tq/K1SZFPTOtr/KBHBeksoGMGw==;" +
        "BlobEndpoint=http://127.0.0.1:10000/devstoreaccount1;"
    const val STORAGE_HOST = "storage.test"
  }

  private val tolgeeProperties = TolgeeProperties()
  private val factory = factory(UrlSecurity(tolgeeProperties))
  private lateinit var server: HttpServer
  private val requests = CopyOnWriteArrayList<String>()

  @BeforeEach
  fun startServer() {
    server = HttpServer.create(InetSocketAddress(InetAddress.getByName("127.0.0.1"), 0), 0)
    server.createContext("/") { exchange ->
      requests.add("${exchange.requestMethod} ${exchange.requestURI.path}")
      exchange.requestBody.readAllBytes()
      exchange.sendResponseHeaders(201, -1)
      exchange.close()
    }
    server.start()
  }

  @AfterEach
  fun stopServer() {
    server.stop(0)
  }

  @Test
  fun `the pinned client connects to the address the resolver vetted`() {
    val urlSecurity =
      mock<UrlSecurity> {
        on { resolveAndValidateHost(eq(STORAGE_HOST), eq(false)) } doReturn listOf(InetAddress.getByName("127.0.0.1"))
      }

    factory(urlSecurity)
      .createSsrfSafe(config(STORAGE_HOST), allowLocalAddresses = false)
      .storeFile("en.json", "{}".toByteArray())

    requests.assert.containsExactly("PUT /account/container/en.json")
  }

  @Test
  fun `the pinned client does not connect to a host the resolver refuses`() {
    val urlSecurity =
      mock<UrlSecurity> {
        on { resolveAndValidateHost(any(), any()) } doThrow BadRequestException(Message.URL_NOT_VALID)
      }
    val request = HttpRequest(HttpMethod.GET, "http://localhost:${server.address.port}/")

    assertThatThrownBy { factory(urlSecurity).pinnedHttpClient.send(request).block() }
      .hasRootCauseInstanceOf(BadRequestException::class.java)

    requests.assert.isEmpty()
  }

  @Test
  fun `the pinned client resolves the target host itself and names it to a proxy`() {
    proxyRequestLineFor("http://$STORAGE_HOST/").assert.isEqualTo("CONNECT $STORAGE_HOST:80 HTTP/1.1")
  }

  @Test
  fun `the pinned client names an https target host to a proxy`() {
    proxyRequestLineFor("https://$STORAGE_HOST/").assert.isEqualTo("CONNECT $STORAGE_HOST:443 HTTP/1.1")
  }

  @Test
  fun `the pinned client does not connect to the proxy for a host the resolver refuses`() {
    val urlSecurity =
      mock<UrlSecurity> {
        on { resolveAndValidateHost(any(), any()) } doThrow BadRequestException(Message.URL_NOT_VALID)
      }
    val request = HttpRequest(HttpMethod.GET, "http://$STORAGE_HOST/")

    ServerSocket(0, 1, InetAddress.getByName("127.0.0.1")).use { proxy ->
      withProxyProperties(host = "127.0.0.1", port = proxy.localPort) {
        assertThatThrownBy { factory(urlSecurity).pinnedHttpClient.send(request).block() }
          .hasRootCauseInstanceOf(BadRequestException::class.java)
      }
      proxy.soTimeout = 100
      assertThrows<SocketTimeoutException> { proxy.accept() }
    }
  }

  @Test
  fun `refuses an endpoint given as a local IP address when the storage is created`() {
    val exception =
      assertThrows<BadRequestException> { factory.createSsrfSafe(config("127.0.0.1"), allowLocalAddresses = false) }

    exception.tolgeeMessage.assert.isEqualTo(Message.URL_NOT_VALID)
  }

  @Test
  fun `a storage created with local addresses allowed reaches a local endpoint`() {
    val storage = factory.createSsrfSafe(config("127.0.0.1"), allowLocalAddresses = true)

    storage.storeFile("en.json", "{}".toByteArray())

    requests.assert.containsExactly("PUT /account/container/en.json")
  }

  @Test
  fun `a storage reaches a local host when the address rules are disabled`() {
    tolgeeProperties.internal.disableUrlSsrfProtection = true

    factory.createSsrfSafe(config("localhost"), allowLocalAddresses = false).storeFile("en.json", "{}".toByteArray())

    requests.assert.containsExactly("PUT /account/container/en.json")
  }

  @Test
  fun `keeps the SDK cause when the connection string is malformed`() {
    val exception =
      assertThrows<InvalidConnectionStringException> {
        factory.create(config(connectionString = "not-a-connection-string", containerName = "container"))
      }
    exception.cause.assert.isInstanceOf(IllegalArgumentException::class.java)
    exception.cause!!
      .message.assert
      .isEqualTo("Invalid connection string.")
  }

  @Test
  fun `reports a missing connection string as invalid rather than as a client creation failure`() {
    assertThrows<InvalidConnectionStringException> {
      factory.create(config(connectionString = null, containerName = "container"))
    }
  }

  @Test
  fun `reports an unparsable endpoint as an invalid connection string, keeping the cause`() {
    val exception =
      assertThrows<InvalidConnectionStringException> {
        factory.create(config(connectionString = BAD_ENDPOINT_CONNECTION_STRING, containerName = "container"))
      }
    exception.cause.assert.isNotNull
  }

  @Test
  fun `accepts a well formed connection string`() {
    assertDoesNotThrow {
      factory.create(config(connectionString = AZURITE_CONNECTION_STRING, containerName = "container"))
    }
  }

  private fun proxyRequestLineFor(url: String): String {
    val resolved = InetAddress.getByAddress(STORAGE_HOST, byteArrayOf(127, 0, 0, 1))
    val urlSecurity =
      mock<UrlSecurity> {
        on { resolveAndValidateHost(eq(STORAGE_HOST), eq(false)) } doReturn listOf(resolved)
      }

    ServerSocket(0, 1, InetAddress.getByName("127.0.0.1")).use { proxy ->
      val requestLine = CompletableFuture.supplyAsync { readRequestLine(proxy) }
      val sending =
        withProxyProperties(host = "127.0.0.1", port = proxy.localPort) {
          factory(urlSecurity).pinnedHttpClient.send(HttpRequest(HttpMethod.GET, url)).subscribe({}, {})
        }
      try {
        val receivedByProxy = requestLine.get(10, TimeUnit.SECONDS)
        verify(urlSecurity, atLeastOnce()).resolveAndValidateHost(STORAGE_HOST, false)
        return receivedByProxy
      } finally {
        sending.dispose()
      }
    }
  }

  private fun readRequestLine(proxy: ServerSocket): String =
    proxy.accept().use {
      it
        .getInputStream()
        .bufferedReader()
        .readLine()
    }

  // The SDK reads each JVM proxy property once per JVM, so the test sets them where the SDK keeps them.
  private fun <T> withProxyProperties(
    host: String,
    port: Int,
    block: () -> T,
  ): T {
    val sdkConfiguration = Configuration.getGlobalConfiguration()
    sdkConfiguration.put("http.proxyHost", host).put("http.proxyPort", port.toString())
    try {
      return block()
    } finally {
      sdkConfiguration.remove("http.proxyHost")
      sdkConfiguration.remove("http.proxyPort")
    }
  }

  private fun factory(urlSecurity: UrlSecurity) =
    AzureFileStorageFactory(urlSecurity, SsrfSafeRequestFactoryProvider(urlSecurity, tolgeeProperties))

  private fun config(host: String) =
    config(
      connectionString =
        "DefaultEndpointsProtocol=http;AccountName=account;AccountKey=dGVzdA==;" +
          "BlobEndpoint=http://$host:${server.address.port}/account;",
      containerName = "container",
    )

  private fun config(
    connectionString: String?,
    containerName: String?,
  ) = object : AzureBlobConfig {
    override var connectionString: String? = connectionString
    override var containerName: String? = containerName
  }
}
