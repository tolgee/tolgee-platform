package io.tolgee.mcp.tools

import io.modelcontextprotocol.client.McpSyncClient
import io.tolgee.AbstractMcpTest
import io.tolgee.exceptions.AuthenticationException
import io.tolgee.fixtures.andIsCreated
import io.tolgee.fixtures.andIsRateLimited
import io.tolgee.fixtures.generateImage
import io.tolgee.security.authentication.JwtService
import io.tolgee.testing.assertions.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertDoesNotThrow
import org.junit.jupiter.api.assertThrows
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.mock.web.MockMultipartFile
import org.springframework.test.context.TestPropertySource
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.ResultActions
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart
import java.net.URI
import java.time.Duration

@TestPropertySource(
  properties = [
    "tolgee.mcp.image-upload-url-expiration-ms=1500",
    "tolgee.mcp.image-upload-url-max-uploads=2",
    "tolgee.cache.enabled=true",
    "tolgee.rate-limits.endpoint-limits=true",
  ],
)
@AutoConfigureMockMvc
class McpImageUploadUrlExpirationTest : AbstractMcpTest() {
  @Autowired lateinit var jwtService: JwtService

  @Autowired lateinit var mockMvc: MockMvc

  @Test
  fun `uploads over the per-user cap are refused, also through a newly issued URL`() {
    val data = createTestDataWithPak()
    val client = createMcpClientWithPak(data.apiKey.encodedKey!!)

    val tokens = List(3) { issueToken(client) }

    upload(tokens[0]).andIsCreated
    upload(tokens[1]).andIsCreated
    upload(tokens[2]).andIsRateLimited
  }

  private fun issueToken(client: McpSyncClient): String =
    URI(callToolAndGetJson(client, "get_image_upload_url")["uploadUrl"].asText()).query.substringAfter("token=")

  private fun upload(token: String): ResultActions {
    val file = MockMultipartFile("image", "shot.jpg", "image/jpeg", generateImage(80, 80).inputStream)
    return mockMvc.perform(multipart("/v2/public/image-upload").file(file).param("token", token))
  }

  @Test
  fun `sub-second lifetime truncates expiresInSeconds and bounds the token's real expiry`() {
    val data = createTestDataWithPak()
    val client = createMcpClientWithPak(data.apiKey.encodedKey!!)
    val json = callToolAndGetJson(client, "get_image_upload_url")

    assertThat(json["expiresInSeconds"].asLong()).isEqualTo(1L)

    val token = URI(json["uploadUrl"].asText()).query.substringAfter("token=")
    assertDoesNotThrow { jwtService.validateTicket(token, JwtService.TicketType.IMG_UPLOAD) }
    moveCurrentDate(Duration.ofSeconds(2))
    assertThrows<AuthenticationException> { jwtService.validateTicket(token, JwtService.TicketType.IMG_UPLOAD) }
  }
}
