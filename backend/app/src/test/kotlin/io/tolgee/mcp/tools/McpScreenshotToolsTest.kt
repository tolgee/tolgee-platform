package io.tolgee.mcp.tools

import io.modelcontextprotocol.client.McpSyncClient
import io.tolgee.AbstractMcpTest
import io.tolgee.development.testDataBuilder.data.BaseTestData
import io.tolgee.model.enums.Scope
import io.tolgee.testing.assertions.Assertions.assertThat
import io.tolgee.util.executeInNewTransaction
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.test.context.TestPropertySource
import org.springframework.transaction.PlatformTransactionManager

@TestPropertySource(properties = ["tolgee.max-screenshots-per-key=2"])
class McpScreenshotToolsTest : AbstractMcpTest() {
  lateinit var data: McpPakTestData
  lateinit var client: McpSyncClient

  @Autowired
  lateinit var transactionManager: PlatformTransactionManager

  @BeforeEach
  fun setup() {
    data = createTestDataWithPak()
    client = createMcpClientWithPak(data.apiKey.encodedKey!!)
  }

  @Test
  fun `upload_image returns image ID`() {
    val json =
      callToolAndGetJson(
        client,
        "upload_image",
        mapOf("image" to MINIMAL_PNG_BASE64),
      )
    assertThat(json["uploadedImageId"]).isNotNull()
    assertThat(json["uploadedImageId"].asLong()).isGreaterThan(0)
  }

  @Test
  fun `upload_image fails with invalid base64`() {
    val result =
      callTool(
        client,
        "upload_image",
        mapOf("image" to "not-valid-base64!!!"),
      )
    assertThat(result.isError).isTrue()
  }

  @Test
  fun `create_keys with screenshots associates uploaded image`() {
    val uploadJson =
      callToolAndGetJson(
        client,
        "upload_image",
        mapOf("image" to MINIMAL_PNG_BASE64),
      )
    val imageId = uploadJson["uploadedImageId"].asLong()

    val createJson =
      callToolAndGetJson(
        client,
        "create_keys",
        mapOf(
          "projectId" to data.projectId,
          "keys" to
            listOf(
              mapOf(
                "name" to "screenshot.test.key",
                "translations" to mapOf("en" to "Test text"),
                "screenshots" to
                  listOf(
                    mapOf("uploadedImageId" to imageId),
                  ),
              ),
            ),
        ),
      )
    assertThat(createJson["created"].asBoolean()).isTrue()

    val key = keyService.find(data.projectId, "screenshot.test.key", null)
    assertThat(key).isNotNull()
    val screenshots = screenshotService.findAll(key!!)
    assertThat(screenshots).isNotEmpty()
  }

  @Test
  fun `positions given to create_keys come back from get_key_screenshots`() {
    val uploadJson =
      callToolAndGetJson(
        client,
        "upload_image",
        mapOf("image" to MINIMAL_PNG_BASE64),
      )
    val imageId = uploadJson["uploadedImageId"].asLong()

    callTool(
      client,
      "create_keys",
      mapOf(
        "projectId" to data.projectId,
        "keys" to
          listOf(
            mapOf(
              "name" to "positioned.key",
              "translations" to mapOf("en" to "Positioned text"),
              "screenshots" to
                listOf(
                  mapOf(
                    "uploadedImageId" to imageId,
                    "positions" to
                      listOf(
                        mapOf("x" to 10, "y" to 20, "width" to 100, "height" to 30),
                      ),
                  ),
                ),
            ),
          ),
      ),
    )

    executeInNewTransaction(transactionManager) {
      val key = keyService.find(data.projectId, "positioned.key", null)
      assertThat(key).isNotNull()
      val screenshots = screenshotService.findAll(key!!)
      assertThat(screenshots).isNotEmpty()
      val positions = key.keyScreenshotReferences.flatMap { it.positions ?: emptyList() }
      assertThat(positions).isNotEmpty()
      val pos = positions.first()
      assertThat(pos.x).isEqualTo(10)
      assertThat(pos.y).isEqualTo(20)
      assertThat(pos.width).isEqualTo(100)
      assertThat(pos.height).isEqualTo(30)
    }

    val listed =
      callToolAndGetJson(
        client,
        "get_key_screenshots",
        mapOf(
          "projectId" to data.projectId,
          "keyName" to "positioned.key",
        ),
      )
    assertThat(listed["screenshots"][0]["positions"][0]["width"].asInt()).isEqualTo(100)
  }

  @Test
  fun `create_keys with same image for multiple keys`() {
    val uploadJson =
      callToolAndGetJson(
        client,
        "upload_image",
        mapOf("image" to MINIMAL_PNG_BASE64),
      )
    val imageId = uploadJson["uploadedImageId"].asLong()

    callTool(
      client,
      "create_keys",
      mapOf(
        "projectId" to data.projectId,
        "keys" to
          listOf(
            mapOf(
              "name" to "multi.key.one",
              "translations" to mapOf("en" to "First"),
              "screenshots" to listOf(mapOf("uploadedImageId" to imageId)),
            ),
            mapOf(
              "name" to "multi.key.two",
              "translations" to mapOf("en" to "Second"),
              "screenshots" to listOf(mapOf("uploadedImageId" to imageId)),
            ),
          ),
      ),
    )

    val key1 = keyService.find(data.projectId, "multi.key.one", null)
    val key2 = keyService.find(data.projectId, "multi.key.two", null)
    assertThat(key1).isNotNull()
    assertThat(key2).isNotNull()
    val screenshots1 = screenshotService.findAll(key1!!)
    val screenshots2 = screenshotService.findAll(key2!!)
    assertThat(screenshots1).hasSize(1)
    assertThat(screenshots2).hasSize(1)
    assertThat(screenshots1.first().id).isEqualTo(screenshots2.first().id)
  }

  @Test
  fun `create_keys merges positions when the same image is referenced twice for one key`() {
    val imageId = uploadImage()

    callTool(
      client,
      "create_keys",
      mapOf(
        "projectId" to data.projectId,
        "keys" to
          listOf(
            mapOf(
              "name" to "dup.key",
              "screenshots" to
                listOf(
                  mapOf(
                    "uploadedImageId" to imageId,
                    "positions" to listOf(mapOf("x" to 1, "y" to 2, "width" to 3, "height" to 4)),
                  ),
                  mapOf(
                    "uploadedImageId" to imageId,
                    "positions" to listOf(mapOf("x" to 5, "y" to 6, "width" to 7, "height" to 8)),
                  ),
                ),
            ),
          ),
      ),
    )

    executeInNewTransaction(transactionManager) {
      val key = keyService.find(data.projectId, "dup.key", null)
      assertThat(key).isNotNull()
      assertThat(screenshotService.findAll(key!!)).hasSize(1)
      val positions = key!!.keyScreenshotReferences.flatMap { it.positions ?: emptyList() }
      assertThat(positions).hasSize(2)
    }
  }

  @Test
  fun `create_keys attaches a screenshot to a key in a namespace`() {
    enableNamespaces(data.projectId)
    val imageId = uploadImage()

    callTool(
      client,
      "create_keys",
      mapOf(
        "projectId" to data.projectId,
        "keys" to
          listOf(
            mapOf(
              "name" to "ns.key",
              "namespace" to "my-ns",
              "screenshots" to listOf(mapOf("uploadedImageId" to imageId)),
            ),
          ),
      ),
    )

    val key = keyService.find(data.projectId, "ns.key", "my-ns")
    assertThat(key).isNotNull()
    assertThat(screenshotService.findAll(key!!)).hasSize(1)
  }

  @Test
  fun `create_keys with a blank namespace still attaches the screenshot`() {
    val imageId = uploadImage()

    val result =
      callTool(
        client,
        "create_keys",
        mapOf(
          "projectId" to data.projectId,
          "keys" to
            listOf(
              mapOf(
                "name" to "blank.ns.key",
                "namespace" to "",
                "screenshots" to listOf(mapOf("uploadedImageId" to imageId)),
              ),
            ),
        ),
      )

    assertThat(result.isError).isFalse()
    val key = keyService.find(data.projectId, "blank.ns.key", null)
    assertThat(key).isNotNull()
    assertThat(screenshotService.findAll(key!!)).hasSize(1)
  }

  @Test
  fun `add_key_screenshots rejects exceeding the per-key screenshot limit`() {
    callTool(
      client,
      "create_keys",
      mapOf("projectId" to data.projectId, "keys" to listOf(mapOf("name" to "limited.key"))),
    )
    val images = (1..3).map { uploadImage() }

    expectToolFailure {
      callTool(
        client,
        "add_key_screenshots",
        mapOf(
          "projectId" to data.projectId,
          "keyScreenshots" to
            listOf(
              mapOf(
                "keyName" to "limited.key",
                "screenshots" to images.map { mapOf("uploadedImageId" to it) },
              ),
            ),
        ),
      )
    }

    val key = keyService.find(data.projectId, "limited.key", null)
    assertThat(screenshotService.findAll(key!!)).isEmpty()
  }

  @Test
  fun `add_key_screenshots rejects an image owned by another user`() {
    callTool(
      client,
      "create_keys",
      mapOf("projectId" to data.projectId, "keys" to listOf(mapOf("name" to "idor.key"))),
    )

    val otherData = createTestDataWithPat()
    val otherClient = createMcpClientWithPat(otherData.pat.token!!)
    val foreignImageId =
      callToolAndGetJson(otherClient, "upload_image", mapOf("image" to MINIMAL_PNG_BASE64))["uploadedImageId"].asLong()

    expectToolFailure {
      callTool(
        client,
        "add_key_screenshots",
        mapOf(
          "projectId" to data.projectId,
          "keyScreenshots" to
            listOf(
              mapOf(
                "keyName" to "idor.key",
                "screenshots" to listOf(mapOf("uploadedImageId" to foreignImageId)),
              ),
            ),
        ),
      )
    }

    val key = keyService.find(data.projectId, "idor.key", null)
    assertThat(screenshotService.findAll(key!!)).isEmpty()
  }

  @Test
  fun `add_key_screenshots rejects a non-existent image id`() {
    callTool(
      client,
      "create_keys",
      mapOf("projectId" to data.projectId, "keys" to listOf(mapOf("name" to "noimg.key"))),
    )

    expectToolFailure {
      callTool(
        client,
        "add_key_screenshots",
        mapOf(
          "projectId" to data.projectId,
          "keyScreenshots" to
            listOf(
              mapOf(
                "keyName" to "noimg.key",
                "screenshots" to listOf(mapOf("uploadedImageId" to 9_999_999)),
              ),
            ),
        ),
      )
    }

    val key = keyService.find(data.projectId, "noimg.key", null)
    assertThat(screenshotService.findAll(key!!)).isEmpty()
  }

  @Test
  fun `create_keys without SCREENSHOTS_UPLOAD scope creates no keys`() {
    val restricted =
      createTestDataWithPak(
        scopes = setOf(Scope.KEYS_CREATE),
        pakKey = "no_screenshot_scope_pak_key",
        base = BaseTestData("no_screenshot_scope_user", "no_screenshot_scope_project"),
      )
    val restrictedClient = createMcpClientWithPak(restricted.apiKey.encodedKey!!)
    val imageId =
      callToolAndGetJson(
        restrictedClient,
        "upload_image",
        mapOf("image" to MINIMAL_PNG_BASE64),
      )["uploadedImageId"].asLong()

    expectToolFailure {
      callTool(
        restrictedClient,
        "create_keys",
        mapOf(
          "projectId" to restricted.projectId,
          "keys" to
            listOf(
              mapOf(
                "name" to "scoped.key",
                "screenshots" to listOf(mapOf("uploadedImageId" to imageId)),
              ),
            ),
        ),
      )
    }

    assertThat(keyService.find(restricted.projectId, "scoped.key", null)).isNull()
  }

  @Test
  fun `upload_image rejects oversized base64`() {
    val oversized = "A".repeat(15_000_001)
    val result = callTool(client, "upload_image", mapOf("image" to oversized))
    assertThat(result.isError).isTrue()
  }

  @Test
  fun `add_key_screenshots associates screenshot with existing key`() {
    callTool(
      client,
      "create_keys",
      mapOf(
        "projectId" to data.projectId,
        "keys" to listOf(mapOf("name" to "existing.key", "translations" to mapOf("en" to "Existing"))),
      ),
    )

    val uploadJson =
      callToolAndGetJson(
        client,
        "upload_image",
        mapOf("image" to MINIMAL_PNG_BASE64),
      )
    val imageId = uploadJson["uploadedImageId"].asLong()

    val json =
      callToolAndGetJson(
        client,
        "add_key_screenshots",
        mapOf(
          "projectId" to data.projectId,
          "keyScreenshots" to
            listOf(
              mapOf(
                "keyName" to "existing.key",
                "screenshots" to listOf(mapOf("uploadedImageId" to imageId)),
              ),
            ),
        ),
      )
    assertThat(json["success"].asBoolean()).isTrue()
    assertThat(json["keyCount"].asInt()).isEqualTo(1)

    val key = keyService.find(data.projectId, "existing.key", null)
    assertThat(key).isNotNull()
    assertThat(screenshotService.findAll(key!!)).isNotEmpty()
  }

  @Test
  fun `add_key_screenshots fails for non-existent key`() {
    val uploadJson =
      callToolAndGetJson(
        client,
        "upload_image",
        mapOf("image" to MINIMAL_PNG_BASE64),
      )
    val imageId = uploadJson["uploadedImageId"].asLong()

    expectToolFailure {
      callTool(
        client,
        "add_key_screenshots",
        mapOf(
          "projectId" to data.projectId,
          "keyScreenshots" to
            listOf(
              mapOf(
                "keyName" to "nonexistent.key",
                "screenshots" to listOf(mapOf("uploadedImageId" to imageId)),
              ),
            ),
        ),
      )
    }
  }

  private fun uploadImage(): Long = uploadImage(client)

  @Test
  fun `get_key_screenshots lists a key's screenshots and remove_key_screenshots removes one`() {
    callTool(
      client,
      "create_keys",
      mapOf(
        "keys" to
          listOf(
            mapOf(
              "name" to "shot.key",
              "screenshots" to
                listOf(mapOf("uploadedImageId" to uploadImage()), mapOf("uploadedImageId" to uploadImage())),
            ),
          ),
      ),
    )

    val listed = callToolAndGetJson(client, "get_key_screenshots", mapOf("keyName" to "shot.key"))["screenshots"]
    assertThat(listed.size()).isEqualTo(2)
    val firstId = listed[0]["screenshotId"].asLong()

    callTool(client, "remove_key_screenshots", mapOf("keyName" to "shot.key", "screenshotIds" to listOf(firstId)))

    val left = callToolAndGetJson(client, "get_key_screenshots", mapOf("keyName" to "shot.key"))["screenshots"]
    assertThat(left.size()).isEqualTo(1)
    assertThat(left[0]["screenshotId"].asLong()).isNotEqualTo(firstId)
  }

  @Test
  fun `get_key_screenshots returns the description given when the screenshot was attached`() {
    callTool(client, "create_keys", mapOf("keys" to listOf(mapOf("name" to "described.key"))))
    callTool(
      client,
      "add_key_screenshots",
      mapOf(
        "keyScreenshots" to
          listOf(
            mapOf(
              "keyName" to "described.key",
              "screenshots" to
                listOf(mapOf("uploadedImageId" to uploadImage(), "description" to "Checkout page, order summary")),
            ),
          ),
      ),
    )

    val listed = callToolAndGetJson(client, "get_key_screenshots", mapOf("keyName" to "described.key"))["screenshots"]

    assertThat(listed[0]["description"].asString()).isEqualTo("Checkout page, order summary")
    assertThat(listed[0].has("originalText")).isFalse()
  }

  @Test
  fun `create_keys rejects an over-long screenshot description and creates no keys`() {
    assertToolFails(
      client,
      "create_keys",
      mapOf(
        "keys" to
          listOf(
            mapOf(
              "name" to "longdescription.key",
              "screenshots" to listOf(mapOf("uploadedImageId" to uploadImage(), "description" to "x".repeat(501))),
            ),
          ),
      ),
      expectedError = "description",
    )

    assertThat(keyService.find(data.projectId, "longdescription.key", null)).isNull()
  }

  @Test
  fun `remove_key_screenshots refuses a screenshot that is not on the key`() {
    callTool(client, "create_keys", mapOf("keys" to listOf(mapOf("name" to "bare.key"))))

    assertToolFails(
      client,
      "remove_key_screenshots",
      mapOf("keyName" to "bare.key", "screenshotIds" to listOf(999999)),
      expectedError = "screenshot_not_of_key",
    )
  }

  @Test
  fun `list_screenshots pages the project's screenshots with their keys`() {
    val checkout = attachScreenshot("Checkout page, order summary", "checkout.title", "checkout.total")
    val login = attachScreenshot("Login form", "login.title")

    val json = callToolAndGetJson(client, "list_screenshots", mapOf())

    assertThat(json["page"].asInt()).isEqualTo(0)
    assertThat(json["totalPages"].asInt()).isEqualTo(1)
    assertThat(json["totalItems"].asInt()).isEqualTo(2)
    val items = json["items"]
    assertThat(items.toList().map { it["screenshotId"].asLong() }).containsExactly(checkout, login)
    assertThat(items[0]["description"].asString()).isEqualTo("Checkout page, order summary")
    assertThat(items[0]["width"].asInt()).isGreaterThan(0)
    assertThat(items[0]["height"].asInt()).isGreaterThan(0)
    assertThat(items[0]["keyCount"].asInt()).isEqualTo(2)
    assertThat(
      items[0]["keys"].toList().map { it["keyName"].asString() },
    ).containsExactly("checkout.title", "checkout.total")
    assertThat(items[0]["keys"][0]["namespace"].isNull).isTrue()
  }

  @Test
  fun `list_screenshots searches the description ignoring case`() {
    val checkout = attachScreenshot("Checkout page, order summary", "checkout.title")
    attachScreenshot("Login form", "login.title")

    val items = callToolAndGetJson(client, "list_screenshots", mapOf("search" to "CHECKOUT"))["items"]

    assertThat(items.toList().map { it["screenshotId"].asLong() }).containsExactly(checkout)
  }

  @Test
  fun `list_screenshots filters by key and fails for an unknown key`() {
    attachScreenshot("Checkout page", "checkout.title")
    val login = attachScreenshot("Login form", "login.title")

    val items = callToolAndGetJson(client, "list_screenshots", mapOf("filterKeyName" to "login.title"))["items"]

    assertThat(items.toList().map { it["screenshotId"].asLong() }).containsExactly(login)
    assertToolFails(
      client,
      "list_screenshots",
      mapOf("filterKeyName" to "no.such.key"),
      expectedError = "key_not_found",
    )
  }

  @Test
  fun `list_screenshots returns the first 20 keys and the full key count`() {
    val keyNames = (1..22).map { "many.key.%02d".format(it) }
    attachScreenshot("Settings page", *keyNames.toTypedArray())

    val item = callToolAndGetJson(client, "list_screenshots", mapOf())["items"][0]

    assertThat(item["keyCount"].asInt()).isEqualTo(22)
    assertThat(item["keys"].toList().map { it["keyName"].asString() }).isEqualTo(keyNames.take(20))
  }

  @Test
  fun `delete_screenshots removes the screenshot from all its keys and deletes it`() {
    val checkout = attachScreenshot("Checkout page", "checkout.title", "checkout.total")
    val login = attachScreenshot("Login form", "login.title")

    val json = callToolAndGetJson(client, "delete_screenshots", mapOf("screenshotIds" to listOf(checkout)))

    assertThat(json["deleted"].asBoolean()).isTrue()
    assertThat(json["screenshotCount"].asInt()).isEqualTo(1)
    assertThat(json["keyCount"].asInt()).isEqualTo(2)
    assertThat(screenshotService.find(checkout)).isNull()
    assertThat(screenshotService.find(login)).isNotNull()
    val left = callToolAndGetJson(client, "get_key_screenshots", mapOf("keyName" to "checkout.title"))["screenshots"]
    assertThat(left.size()).isEqualTo(0)
  }

  @Test
  fun `delete_screenshots deletes nothing when one id is unknown`() {
    val checkout = attachScreenshot("Checkout page", "checkout.title")

    assertToolFails(
      client,
      "delete_screenshots",
      mapOf("screenshotIds" to listOf(checkout, 999999)),
      expectedError = "resource_not_found",
    )

    assertThat(screenshotService.find(checkout)).isNotNull()
  }

  @Test
  fun `a screenshot of another project is neither listed nor deleted`() {
    val foreign = attachScreenshot("Foreign page", "foreign.key")
    val other =
      createTestDataWithPak(
        pakKey = "other_project_pak",
        base = BaseTestData(userName = "other_pak_user", projectName = "other_pak_project"),
      )
    val otherClient = createMcpClientWithPak(other.apiKey.encodedKey!!)

    assertThat(callToolAndGetJson(otherClient, "list_screenshots", mapOf())["items"].size()).isEqualTo(0)
    assertToolFails(
      otherClient,
      "delete_screenshots",
      mapOf("screenshotIds" to listOf(foreign)),
      expectedError = "resource_not_found",
    )
    assertThat(screenshotService.find(foreign)).isNotNull()
  }

  private fun attachScreenshot(
    description: String,
    vararg keyNames: String,
  ): Long {
    val screenshot = mapOf("uploadedImageId" to uploadImage(), "description" to description)
    callTool(
      client,
      "create_keys",
      mapOf("keys" to keyNames.map { mapOf("name" to it, "screenshots" to listOf(screenshot)) }),
    )
    return callToolAndGetJson(client, "get_key_screenshots", mapOf("keyName" to keyNames.first()))["screenshots"][0][
      "screenshotId",
    ].asLong()
  }
}
