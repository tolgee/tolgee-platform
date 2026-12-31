package io.tolgee.unit.component.fileStorage

import com.sun.net.httpserver.HttpServer
import io.tolgee.component.fileStorage.S3FileStorage
import io.tolgee.component.fileStorage.S3FileStorageFactory
import io.tolgee.configuration.tolgee.ContentStorageS3Properties
import io.tolgee.configuration.tolgee.TolgeeProperties
import io.tolgee.constants.Message
import io.tolgee.exceptions.BadRequestException
import io.tolgee.util.SsrfSafeRequestFactoryProvider
import io.tolgee.util.UrlSecurity
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.mockito.kotlin.mock
import java.net.InetSocketAddress

class S3FileStorageFactoryTest {
  private lateinit var server: HttpServer
  private val aclHeaders = mutableListOf<String?>()
  private val securityTokens = mutableListOf<String?>()
  private val serverCredentials =
    mapOf(
      "aws.accessKeyId" to "server-key-id",
      "aws.secretAccessKey" to "server-secret",
      "aws.sessionToken" to "server-session-token",
    )

  @BeforeEach
  fun startServer() {
    server = HttpServer.create(InetSocketAddress("localhost", 0), 0)
    server.createContext("/") { exchange ->
      aclHeaders.add(exchange.requestHeaders.getFirst("x-amz-acl"))
      securityTokens.add(exchange.requestHeaders.getFirst("x-amz-security-token"))
      exchange.requestBody.readAllBytes()
      exchange.sendResponseHeaders(200, -1)
      exchange.close()
    }
    server.start()
  }

  @AfterEach
  fun stopServer() {
    server.stop(0)
  }

  @Test
  fun `server-configured storage uploads as public-read when publicRead is set`() {
    store(publicRead = true)
    assertThat(aclHeaders).containsExactly("public-read")
  }

  @Test
  fun `server-configured storage uploads without ACL by default`() {
    store(publicRead = false)
    assertThat(aclHeaders).containsExactly(null)
  }

  @ParameterizedTest
  @CsvSource(
    nullValues = ["null"],
    value = [
      "null, null, S3_ACCESS_KEY_REQUIRED",
      "'', '', S3_ACCESS_KEY_REQUIRED",
      "' ', ' ', S3_ACCESS_KEY_REQUIRED",
      "'', secret-key, S3_ACCESS_KEY_REQUIRED",
      "access-key, '', S3_SECRET_KEY_REQUIRED",
    ],
  )
  fun `user-supplied storage without keys never uses the server's own AWS credentials`(
    accessKey: String?,
    secretKey: String?,
    expectedMessage: Message,
  ) {
    val result =
      withServerCredentials {
        runCatching {
          userSuppliedStorage(accessKey, secretKey).storeFile("en.json", "{}".toByteArray())
        }
      }

    assertThat(securityTokens).isEmpty()
    assertThat(result.exceptionOrNull()).isInstanceOfSatisfying(BadRequestException::class.java) {
      assertThat(it.tolgeeMessage).isEqualTo(expectedMessage)
    }
  }

  @Test
  fun `user-supplied storage with keys uploads with those keys`() {
    withServerCredentials {
      userSuppliedStorage("access-key", "secret-key").storeFile("en.json", "{}".toByteArray())
    }

    assertThat(securityTokens).containsExactly(null)
  }

  private fun userSuppliedStorage(
    accessKey: String?,
    secretKey: String?,
  ): S3FileStorage {
    val tolgeeProperties = TolgeeProperties()
    val requestFactoryProvider = SsrfSafeRequestFactoryProvider(UrlSecurity(tolgeeProperties), tolgeeProperties)
    return S3FileStorageFactory(requestFactoryProvider)
      .createSsrfSafe(properties(accessKey, secretKey), allowLocalAddresses = true)
  }

  private fun <T> withServerCredentials(block: () -> T): T {
    val original = serverCredentials.keys.associateWith { System.getProperty(it) }
    serverCredentials.forEach { (key, value) -> System.setProperty(key, value) }
    try {
      return block()
    } finally {
      original.forEach { (key, value) ->
        if (value == null) System.clearProperty(key) else System.setProperty(key, value)
      }
    }
  }

  private fun store(publicRead: Boolean) {
    S3FileStorageFactory(mock())
      .create(properties(publicRead = publicRead))
      .storeFile("en.json", "{}".toByteArray())
  }

  private fun properties(
    accessKey: String? = "access-key",
    secretKey: String? = "secret-key",
    publicRead: Boolean = false,
  ) = ContentStorageS3Properties(
    bucketName = "bucket",
    accessKey = accessKey,
    secretKey = secretKey,
    endpoint = "http://localhost:${server.address.port}",
    signingRegion = "us-east-1",
    publicRead = publicRead,
  )
}
