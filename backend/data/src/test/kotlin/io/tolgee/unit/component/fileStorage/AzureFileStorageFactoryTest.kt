package io.tolgee.unit.component.fileStorage

import com.sun.net.httpserver.HttpServer
import io.tolgee.component.fileStorage.AzureFileStorageFactory
import io.tolgee.component.fileStorage.FileStorage
import io.tolgee.configuration.tolgee.TolgeeProperties
import io.tolgee.constants.Message
import io.tolgee.exceptions.BadRequestException
import io.tolgee.exceptions.InvalidConnectionStringException
import io.tolgee.model.contentDelivery.AzureBlobConfig
import io.tolgee.testing.assert
import io.tolgee.util.SsrfSafeRequestFactoryProvider
import io.tolgee.util.UrlSecurity
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertDoesNotThrow
import org.junit.jupiter.api.assertThrows
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.doThrow
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.timeout
import org.mockito.kotlin.verify
import java.net.InetAddress
import java.net.InetSocketAddress
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.concurrent.thread

class AzureFileStorageFactoryTest {
  companion object {
    const val BAD_ENDPOINT_CONNECTION_STRING =
      "DefaultEndpointsProtocol=http;AccountName=unit;AccountKey=dGVzdA==;BlobEndpoint=::not-a-url::;"
    const val AZURITE_CONNECTION_STRING =
      "DefaultEndpointsProtocol=http;AccountName=devstoreaccount1;" +
        "AccountKey=Eby8vdM02xNOcqFlqUwJPLlmEtlCDXJ1OUzFT50uSRZ6IFsuFq2UVErCz4I6tq/K1SZFPTOtr/KBHBeksoGMGw==;" +
        "BlobEndpoint=http://127.0.0.1:10000/devstoreaccount1;"
    const val STORAGE_HOST = "storage.test"
    const val TIME_FOR_A_REQUEST_TO_ARRIVE_MS = 500L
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

    pinnedStorage(urlSecurity, STORAGE_HOST).storeFile("en.json", "{}".toByteArray())

    requests.assert.containsExactly("PUT /account/container/en.json")
  }

  @Test
  fun `the pinned client does not connect to a host the resolver refuses`() {
    val urlSecurity =
      mock<UrlSecurity> {
        on { resolveAndValidateHost(any(), any()) } doThrow BadRequestException(Message.URL_NOT_VALID)
      }
    val storage = pinnedStorage(urlSecurity, "localhost")

    uploadUntilTheResolverHasRefused(storage, urlSecurity, "localhost")

    requests.assert.isEmpty()
  }

  @Test
  fun `the pinned client refuses an endpoint given as a local address`() {
    val exception =
      assertThrows<BadRequestException> { factory.createSsrfSafe(config("127.0.0.1"), allowLocalAddresses = false) }

    exception.tolgeeMessage.assert.isEqualTo(Message.URL_NOT_VALID)
  }

  @Test
  fun `reaches a local endpoint when local addresses are allowed`() {
    val storage = factory.createSsrfSafe(config("127.0.0.1"), allowLocalAddresses = true)

    storage.storeFile("en.json", "{}".toByteArray())

    requests.assert.containsExactly("PUT /account/container/en.json")
  }

  @Test
  fun `the pinned client reaches a local host when the address rules are disabled`() {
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

  private fun factory(urlSecurity: UrlSecurity) =
    AzureFileStorageFactory(urlSecurity, SsrfSafeRequestFactoryProvider(urlSecurity, tolgeeProperties))

  private fun pinnedStorage(
    urlSecurity: UrlSecurity,
    host: String,
  ) = factory(urlSecurity).createSsrfSafe(config(host), allowLocalAddresses = false)

  private fun uploadUntilTheResolverHasRefused(
    storage: FileStorage,
    urlSecurity: UrlSecurity,
    host: String,
  ) {
    val uploadTheSdkKeepsRetrying =
      thread(isDaemon = true) { runCatching { storage.storeFile("en.json", "{}".toByteArray()) } }
    verify(urlSecurity, timeout(10_000)).resolveAndValidateHost(host, false)
    uploadTheSdkKeepsRetrying.join(TIME_FOR_A_REQUEST_TO_ARRIVE_MS)
  }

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
