package io.tolgee.api.v2.controllers.v2ImageUploadController

import io.tolgee.AbstractMcpTest
import io.tolgee.component.KeyGenerator
import io.tolgee.fixtures.OAuth2TestTokens
import io.tolgee.fixtures.andAssertThatJson
import io.tolgee.fixtures.andIsCreated
import io.tolgee.fixtures.andIsForbidden
import io.tolgee.fixtures.andIsOk
import io.tolgee.fixtures.generateImage
import io.tolgee.model.enums.Scope
import io.tolgee.repository.oauth2.OAuth2GrantRepository
import io.tolgee.security.oauth2.OAuth2Audience
import io.tolgee.testing.assert
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.mock.web.MockMultipartFile
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.ResultActions
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete as deleteRequest

@AutoConfigureMockMvc
class ImageUploadScopeTest : AbstractMcpTest() {
  @Autowired
  private lateinit var mockMvc: MockMvc

  @Autowired
  private lateinit var oauth2GrantRepository: OAuth2GrantRepository

  @Autowired
  private lateinit var keyGenerator: KeyGenerator

  private lateinit var oauth2Tokens: OAuth2TestTokens

  @BeforeEach
  fun setup() {
    oauth2Tokens = OAuth2TestTokens(oauth2GrantRepository, userAccountService, keyGenerator)
  }

  @AfterEach
  fun deleteTokens() {
    oauth2Tokens.deleteAll()
  }

  @Test
  fun `REST upload is refused for an API key without the upload scope`() {
    val data = createTestDataWithPak(setOf(Scope.TRANSLATIONS_VIEW))

    upload("X-API-Key", pakOf(data)).andIsForbidden.andAssertThatJson {
      node("code").isEqualTo("operation_not_permitted")
      node("params[0]").isEqualTo("screenshots.upload")
    }
    storedImageCount(data).assert.isEqualTo(0)
  }

  @Test
  fun `REST upload works for an API key with only the upload scope`() {
    val data = createTestDataWithPak(setOf(Scope.SCREENSHOTS_UPLOAD))

    upload("X-API-Key", pakOf(data)).andIsCreated
  }

  @Test
  fun `REST upload works for an API key with the admin scope`() {
    val data = createTestDataWithPak(setOf(Scope.ADMIN))

    upload("X-API-Key", pakOf(data)).andIsCreated
  }

  @Test
  fun `REST upload works for a personal access token`() {
    val data = createTestDataWithPat()

    upload("X-API-Key", "tgpat_${data.pat.token}").andIsCreated
  }

  @Test
  fun `REST upload follows the scopes of an OAuth token`() {
    val data = createTestDataWithPak()

    upload("Authorization", bearer(data, Scope.TRANSLATIONS_VIEW, OAuth2Audience.API)).andIsForbidden
    upload("Authorization", bearer(data, Scope.SCREENSHOTS_UPLOAD, OAuth2Audience.API)).andIsCreated
  }

  @Test
  fun `REST delete is refused for an API key without the upload scope`() {
    val data = createTestDataWithPak(setOf(Scope.TRANSLATIONS_VIEW))
    val image = storeImage(data)

    delete(image.id, pakOf(data)).andIsForbidden
    imageUploadService.find(listOf(image.id)).assert.hasSize(1)
  }

  @Test
  fun `REST delete works for an API key with only the upload scope`() {
    val data = createTestDataWithPak(setOf(Scope.SCREENSHOTS_UPLOAD))
    val image = storeImage(data)

    delete(image.id, pakOf(data)).andIsOk
    imageUploadService.find(listOf(image.id)).assert.isEmpty()
  }

  @Test
  fun `get_image_upload_url is refused for an API key without the upload scope`() {
    val data = createTestDataWithPak(setOf(Scope.TRANSLATIONS_VIEW))

    assertToolFails(createMcpClientWithPak(data.apiKey.encodedKey!!), "get_image_upload_url")
  }

  @Test
  fun `upload_image is refused for an API key without the upload scope`() {
    val data = createTestDataWithPak(setOf(Scope.TRANSLATIONS_VIEW))
    val client = createMcpClientWithPak(data.apiKey.encodedKey!!)

    assertToolFails(client, "upload_image", mapOf("image" to MINIMAL_PNG_BASE64))
    storedImageCount(data).assert.isEqualTo(0)
  }

  @Test
  fun `MCP upload tools work for an API key with only the upload scope`() {
    val data = createTestDataWithPak(setOf(Scope.SCREENSHOTS_UPLOAD))
    val client = createMcpClientWithPak(data.apiKey.encodedKey!!)

    assertToolSucceeds(client, "get_image_upload_url")
    assertToolSucceeds(client, "upload_image", mapOf("image" to MINIMAL_PNG_BASE64))
  }

  @Test
  fun `MCP upload tools are refused for an OAuth token without the upload scope`() {
    val data = createTestDataWithPak()
    val token = issueToken(data, Scope.TRANSLATIONS_VIEW, OAuth2Audience.MCP)
    val client = createMcpClientWithBearer(token)

    assertToolFails(client, "get_image_upload_url")
    assertToolFails(client, "upload_image", mapOf("image" to MINIMAL_PNG_BASE64))
  }

  private fun upload(
    header: String,
    credential: String,
  ): ResultActions {
    val file = MockMultipartFile("image", "shot.png", "image/png", generateImage().inputStream)
    return mockMvc.perform(multipart("/v2/image-upload").file(file).header(header, credential))
  }

  private fun storeImage(data: McpPakTestData) =
    imageUploadService.store(generateImage(), userAccountService.get(data.userAccountId), null)

  private fun delete(
    imageId: Long,
    apiKey: String,
  ): ResultActions = mockMvc.perform(deleteRequest("/v2/image-upload/$imageId").header("X-API-Key", apiKey))

  private fun pakOf(data: McpPakTestData) = "tgpak_${data.apiKey.encodedKey}"

  private fun bearer(
    data: McpPakTestData,
    scope: Scope,
    audience: OAuth2Audience,
  ) = "Bearer ${issueToken(data, scope, audience)}"

  private fun issueToken(
    data: McpPakTestData,
    scope: Scope,
    audience: OAuth2Audience,
  ) = oauth2Tokens.issue(data.userAccountId, listOf(scope.value), projectIds = null, audience = audience)

  private fun storedImageCount(data: McpPakTestData): Long =
    imageUploadService.uploadedImageRepository.countAllByUserAccount(userAccountService.get(data.userAccountId))
}
