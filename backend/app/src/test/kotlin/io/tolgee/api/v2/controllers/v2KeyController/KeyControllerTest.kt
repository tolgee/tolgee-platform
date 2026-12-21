package io.tolgee.api.v2.controllers.v2KeyController

import io.tolgee.ProjectAuthControllerTest
import io.tolgee.constants.Message
import io.tolgee.development.testDataBuilder.data.KeysTestData
import io.tolgee.development.testDataBuilder.data.LanguagePermissionsTestData
import io.tolgee.dtos.request.key.CreateKeyDto
import io.tolgee.dtos.request.key.EditKeyDto
import io.tolgee.fixtures.andAssertError
import io.tolgee.fixtures.andAssertThatJson
import io.tolgee.fixtures.andHasErrorMessage
import io.tolgee.fixtures.andIsBadRequest
import io.tolgee.fixtures.andIsCreated
import io.tolgee.fixtures.andIsForbidden
import io.tolgee.fixtures.andIsForbiddenFor
import io.tolgee.fixtures.andIsOk
import io.tolgee.fixtures.andPrettyPrint
import io.tolgee.fixtures.generateImage
import io.tolgee.fixtures.isValidId
import io.tolgee.fixtures.node
import io.tolgee.model.enums.Scope
import io.tolgee.model.key.KeyUsageContextItem
import io.tolgee.testing.annotations.ProjectApiKeyAuthTestMethod
import io.tolgee.testing.annotations.ProjectJWTAuthTestMethod
import io.tolgee.testing.assert
import io.tolgee.testing.assertions.Assertions.assertThat
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import tools.jackson.module.kotlin.jacksonObjectMapper
import tools.jackson.module.kotlin.readValue
import java.math.BigDecimal

@SpringBootTest
@AutoConfigureMockMvc
class KeyControllerTest : ProjectAuthControllerTest("/v2/projects/") {
  companion object {
    val MAX_OK_NAME = (1..2000).joinToString("") { "a" }
    val LONGER_NAME = (1..2001).joinToString("") { "a" }
  }

  lateinit var testData: KeysTestData

  @BeforeEach
  fun setup() {
    testData = KeysTestData()
  }

  @ProjectJWTAuthTestMethod
  @Test
  fun `returns bad request when sorting by an unknown property`() {
    saveTestDataAndPrepare()
    performProjectAuthGet("keys?sort=keyName")
      .andIsBadRequest
      .andAssertThatJson {
        node("code").isEqualTo("unknown_sort_property")
      }
  }

  @ProjectJWTAuthTestMethod
  @Test
  fun `returns bad request when sorting dereferences a basic property`() {
    saveTestDataAndPrepare()
    performProjectAuthGet("keys?sort=name.nope")
      .andIsBadRequest
      .andAssertThatJson {
        node("code").isEqualTo("unknown_sort_property")
      }
  }

  @ProjectJWTAuthTestMethod
  @Test
  fun `returns all keys`() {
    testData.addNKeys(120)
    testData.addNBranchedKeys(10)
    saveTestDataAndPrepare()
    performProjectAuthGet("keys")
      .andIsOk
      .andAssertThatJson {
        node("_embedded.keys") {
          isArray.hasSize(20)
          node("[0].id").isValidId
          node("[1].name").isEqualTo("second_key")
          node("[2].namespace").isEqualTo("null")
          node("[1].description").isEqualTo("description")
        }
        node("page.totalElements").isNumber.isEqualTo(BigDecimal(123))
      }
    performProjectAuthGet("keys?page=1")
      .andIsOk
      .andAssertThatJson {
        node("_embedded.keys") {
          isArray.hasSize(20)
          node("[0].id").isValidId
          node("[1].name").isEqualTo("key_19")
          node("[2].namespace").isEqualTo("null")
        }
      }
  }

  @ProjectJWTAuthTestMethod
  @Test
  fun `returns single key`() {
    saveTestDataAndPrepare()
    val keyId = testData.keyWithReferences.id
    performProjectAuthGet("keys/$keyId")
      .andIsOk
      .andAssertThatJson {
        node("id").isValidId
        node("name").isEqualTo("key_with_referecnces")
        node("namespace").isNull()
        node("description").isNull()
        node("custom").isObject.containsKeys("custom")
      }
  }

  @ProjectJWTAuthTestMethod
  @Test
  fun `does not create key when not valid`() {
    saveTestDataAndPrepare()

    performProjectAuthPost("keys", CreateKeyDto(name = ""))
      .andIsBadRequest.andPrettyPrint
      .andAssertThatJson {
        node("STANDARD_VALIDATION") {
          node("name").isString
        }
      }

    performProjectAuthPost("keys", CreateKeyDto(name = LONGER_NAME))
      .andIsBadRequest.andPrettyPrint
      .andAssertThatJson {
        node("STANDARD_VALIDATION") {
          node("name").isEqualTo("length must be between 1 and 2000")
        }
      }
  }

  @ProjectJWTAuthTestMethod
  @Test
  fun `does not create key when key exists`() {
    saveTestDataAndPrepare()

    performProjectAuthPost("keys", CreateKeyDto(name = "first_key"))
      .andIsBadRequest
      .andAssertError
      .isCustomValidation
      .hasMessage("key_exists")
  }

  @ProjectJWTAuthTestMethod
  @Test
  fun `updates key name`() {
    saveTestDataAndPrepare()

    performProjectAuthPut("keys/${testData.firstKey.id}", EditKeyDto(name = "test"))
      .andIsOk.andPrettyPrint
      .andAssertThatJson {
        node("name").isEqualTo("test")
      }
  }

  @ProjectJWTAuthTestMethod
  @Test
  fun `updates key description`() {
    saveTestDataAndPrepare()

    performProjectAuthPut("keys/${testData.firstKey.id}", EditKeyDto(name = "name", description = "desc"))
      .andIsOk.andPrettyPrint
      .andAssertThatJson {
        node("description").isEqualTo("desc")
      }
  }

  @ProjectJWTAuthTestMethod
  @Test
  fun `usage context is kept when omitted and cleared by an empty list`() {
    saveTestDataAndPrepare()
    val path = "keys/${testData.firstKey.id}"
    val usageContext = listOf(KeyUsageContextItem("CheckoutSummary", "Order total box"))

    performProjectAuthPut(path, EditKeyDto(name = "name", usageContext = usageContext)).andIsOk.andAssertThatJson {
      node("usageContext[0].component").isEqualTo("CheckoutSummary")
    }
    performProjectAuthPut(path, EditKeyDto(name = "name")).andIsOk.andAssertThatJson {
      node("usageContext[0].description").isEqualTo("Order total box")
    }
    performProjectAuthPut(path, EditKeyDto(name = "name", usageContext = listOf())).andIsOk.andAssertThatJson {
      node("usageContext").isNull()
    }
  }

  @ProjectJWTAuthTestMethod
  @Test
  fun `refuses usage context with a blank component`() {
    saveTestDataAndPrepare()

    performProjectAuthPut(
      "keys/${testData.firstKey.id}",
      EditKeyDto(name = "name", usageContext = listOf(KeyUsageContextItem(" ", ""))),
    ).andIsBadRequest
  }

  @ProjectJWTAuthTestMethod
  @Test
  fun `does not update if invalid`() {
    saveTestDataAndPrepare()

    performProjectAuthPut("keys/${testData.firstKey.id}", EditKeyDto(name = ""))
      .andIsBadRequest
    performProjectAuthPut("keys/${testData.firstKey.id}", EditKeyDto(name = LONGER_NAME))
      .andIsBadRequest
  }

  @ProjectJWTAuthTestMethod
  @Test
  fun `does not update if from other project`() {
    saveTestDataAndPrepare()

    projectSupplier = { testData.project2 }
    performProjectAuthPut("keys/${testData.firstKey.id}", EditKeyDto(name = "aasda"))
      .andIsBadRequest
      .andAssertThatJson {
        node("code").isEqualTo("key_not_from_project")
      }
  }

  @ProjectJWTAuthTestMethod
  @Test
  fun `deletes single key`() {
    saveTestDataAndPrepare()

    performProjectAuthDelete("keys/${testData.firstKey.id}", null).andIsOk
    assertThat(keyService.findOptional(testData.firstKey.id)).isPresent
    assertThat(keyService.findOptional(testData.firstKey.id).get().deletedAt).isNotNull()
  }

  @ProjectJWTAuthTestMethod
  @Test
  fun `deletes single key with references`() {
    saveTestDataAndPrepare()

    performProjectAuthDelete("keys/${testData.keyWithReferences.id}", null).andIsOk
    assertThat(keyService.findOptional(testData.keyWithReferences.id)).isPresent
    assertThat(keyService.findOptional(testData.keyWithReferences.id).get().deletedAt).isNotNull()
  }

  @ProjectJWTAuthTestMethod
  @Test
  fun `doesn't delete screenshot when another reference exists`() {
    saveTestDataAndPrepare()

    performProjectAuthDelete("keys/${testData.keyWithReferences.id}", null).andIsOk
    screenshotService.find(testData.screenshot.id).assert.isNotNull
  }

  @ProjectJWTAuthTestMethod
  @Test
  fun `deletes multiple keys with references`() {
    saveTestDataAndPrepare()

    performProjectAuthDelete("keys/${testData.keyWithReferences.id},${testData.keyWithReferences.id}", null).andIsOk
    assertThat(keyService.findOptional(testData.keyWithReferences.id)).isPresent
    assertThat(keyService.findOptional(testData.keyWithReferences.id).get().deletedAt).isNotNull()
  }

  @ProjectJWTAuthTestMethod
  @Test
  fun `does not delete if not in project`() {
    saveTestDataAndPrepare()

    projectSupplier = { testData.project2 }
    performProjectAuthDelete("keys/${testData.firstKey.id}", null)
      .andIsBadRequest
      .andAssertThatJson {
        node("code").isEqualTo("key_not_from_project")
      }
  }

  @ProjectJWTAuthTestMethod
  @Test
  fun `deletes multiple keys`() {
    saveTestDataAndPrepare()

    projectSupplier = { testData.project }
    performProjectAuthDelete("keys/${testData.firstKey.id},${testData.secondKey.id}", null).andIsOk
    assertThat(keyService.findOptional(testData.firstKey.id).get().deletedAt).isNotNull()
    assertThat(keyService.findOptional(testData.secondKey.id).get().deletedAt).isNotNull()
  }

  @ProjectJWTAuthTestMethod
  @Test
  fun `deletes multiple keys via post`() {
    saveTestDataAndPrepare()

    projectSupplier = { testData.project }
    performProjectAuthDelete(
      "keys",
      mapOf("ids" to listOf(testData.firstKey.id, testData.secondKey.id)),
    ).andIsOk
    assertThat(keyService.findOptional(testData.firstKey.id).get().deletedAt).isNotNull()
    assertThat(keyService.findOptional(testData.secondKey.id).get().deletedAt).isNotNull()
  }

  @ProjectJWTAuthTestMethod
  @Test
  fun `does not delete multiple if not in project`() {
    saveTestDataAndPrepare()

    projectSupplier = { testData.project2 }
    performProjectAuthDelete("keys/${testData.secondKey.id},${testData.firstKey.id}", null)
      .andIsBadRequest
      .andAssertThatJson {
        node("code").isEqualTo("key_not_from_project")
      }
  }

  @ProjectJWTAuthTestMethod
  @Test
  fun `imports keys`() {
    saveTestDataAndPrepare()

    projectSupplier = { testData.project }
    performProjectAuthPost(
      "keys/import",
      mapOf(
        "keys" to
          listOf(
            mapOf(
              "name" to "first_key",
              "translations" to
                mapOf("en" to "hello"),
              "description" to "description",
              "tags" to listOf("tag1", "tag2"),
            ),
            mapOf(
              "name" to "new_key",
              "description" to "description",
              "translations" to
                mapOf("en" to "hello"),
              "tags" to listOf("tag1", "tag2", "test"),
              "custom" to mapOf("reactComponent" to "SignUpButton"),
            ),
            mapOf(
              "name" to "key_without_tags",
              "translations" to
                mapOf("en" to "hello"),
            ),
            mapOf(
              "name" to "key_with_empty_tags",
              "translations" to
                mapOf("en" to "hello"),
              "tags" to listOf<String>(),
            ),
          ),
      ),
    ).andIsOk

    executeInNewTransaction {
      val firstKey = keyService.get(testData.firstKey.id)
      firstKey.translations
        .find { it.language.tag == "en" }
        .assert
        .isNull()
      firstKey.keyMeta
        ?.description.assert
        .isNull()

      val key =
        projectService.get(testData.project.id).keys.find {
          it.name == "new_key"
        }
      key!!
        .keyMeta!!
        .description.assert
        .isEqualTo("description")

      key.keyMeta!!
        .custom.assert
        .isEqualTo(mapOf("reactComponent" to "SignUpButton"))

      key.assert.isNotNull()
      key.keyMeta!!
        .tags.assert
        .hasSize(3)
      key.translations
        .find { it.language.tag == "en" }!!
        .text.assert
        .isEqualTo("hello")
      key.branch.assert.isNotNull
      key.branch
        ?.name.assert
        .isEqualTo("main")
    }
  }

  @ProjectJWTAuthTestMethod
  @Test
  fun `import keys rejects oversized custom`() {
    saveTestDataAndPrepare()

    projectSupplier = { testData.project }
    performProjectAuthPost(
      "keys/import",
      mapOf(
        "keys" to
          listOf(
            mapOf(
              "name" to "toobig_key",
              "translations" to mapOf("en" to "hello"),
              "custom" to mapOf("blob" to "x".repeat(6000)),
            ),
          ),
      ),
    ).andIsBadRequest.andAssertError.hasCode("custom_values_json_too_long")
  }

  @ProjectJWTAuthTestMethod
  @Test
  fun `imports single key with no tags`() {
    saveTestDataAndPrepare()

    projectSupplier = { testData.project }
    performProjectAuthPost(
      "keys/import",
      mapOf(
        "keys" to
          listOf(
            mapOf(
              "name" to "first_key",
              "translations" to
                mapOf("en" to "hello"),
            ),
          ),
      ),
    ).andIsOk
  }

  @ProjectJWTAuthTestMethod
  @Test
  fun `imports keys with same tags`() {
    testData.project.useNamespaces = true
    saveTestDataAndPrepare()

    projectSupplier = { testData.project }
    performProjectAuthPost(
      "keys/import",
      jacksonObjectMapper().readValue(
        """
        {
        	"keys": [
        		{
        			"name": "FavoriteMapTooltip",
        			"namespace": "QuickActions",
        			"translations":
        			{
        				"en": "Path: {0}"
        			},
        			"tags": [
        				"OriginalText:Path: {0}",
        				"OriginalHash:3103973689"
        			]
        		},
        		{
        			"name": "RecentMapTooltip",
        			"namespace": "QuickActions",
        			"translations":
        			{
        				"en": "Path: {0}"
        			},
        			"tags": [
        				"OriginalText:Path: {0}",
        				"OriginalHash:3103973689"
        			]
        		}
        	]
        }
        """.trimIndent(),
      ),
    ).andIsOk
  }

  @ProjectJWTAuthTestMethod
  @Test
  fun `new translations are not outdated`() {
    saveTestDataAndPrepare()
    performProjectAuthPost(
      "keys",
      CreateKeyDto(name = "super_key", translations = mapOf("en" to "Hello", "de" to "Hallo")),
    ).andIsCreated

    executeInNewTransaction {
      keyService.find(testData.project.id, "super_key", null)!!.translations.forEach {
        it.outdated.assert.isFalse()
      }
    }
  }

  @ProjectJWTAuthTestMethod
  @Test
  fun `import keys checks permissions`() {
    val testData = LanguagePermissionsTestData()
    testDataService.saveTestData(testData.root)

    projectSupplier = { testData.project }
    userAccount = testData.viewEnOnlyUser
    performProjectAuthPost(
      "keys/import",
      mapOf(
        "keys" to
          listOf(
            mapOf(
              "name" to "first_key",
              "translations" to
                mapOf("de" to "hello"),
            ),
          ),
      ),
    ).andIsForbidden
  }

  @ProjectJWTAuthTestMethod
  @Test
  fun `import keys refuses translations in a language the user may not translate`() {
    val testData = LanguagePermissionsTestData()
    testDataService.saveTestData(testData.root)
    projectSupplier = { testData.project }
    userAccount = testData.keysCreateTranslateEnOnlyUser

    performProjectAuthPost("keys/import", importOneKey("de_key", mapOf("translations" to mapOf("de" to "Hallo"))))
      .andIsForbidden
      .andHasErrorMessage(Message.LANGUAGE_NOT_PERMITTED)
    keyService.find(testData.project.id, "de_key", null).assert.isNull()
    performProjectAuthPost("keys/import", importOneKey("en_key", mapOf("translations" to mapOf("en" to "Hello"))))
      .andIsOk
    testDataService.cleanTestData(testData.root)
  }

  @ProjectApiKeyAuthTestMethod(scopes = [Scope.KEYS_CREATE])
  @Test
  fun `import keys checks permissions on translations`() {
    saveTestDataAndPrepare()

    performProjectAuthPost("keys/import", importOneKey("new_key", mapOf("translations" to mapOf("en" to "Hello"))))
      .andIsForbiddenFor(Scope.TRANSLATIONS_EDIT)
    keyService.find(testData.project.id, "new_key", null).assert.isNull()
  }

  @ProjectApiKeyAuthTestMethod(scopes = [Scope.KEYS_CREATE, Scope.TRANSLATIONS_EDIT])
  @Test
  fun `import keys checks permissions on screenshots`() {
    saveTestDataAndPrepare()
    val image = imageUploadService.store(generateImage(100, 100), userAccount!!, null)

    performProjectAuthPost(
      "keys/import",
      importOneKey("new_key", mapOf("screenshots" to listOf(mapOf("uploadedImageId" to image.id)))),
    ).andIsForbiddenFor(Scope.SCREENSHOTS_UPLOAD)
    keyService.find(testData.project.id, "new_key", null).assert.isNull()
  }

  @ProjectApiKeyAuthTestMethod(scopes = [Scope.KEYS_CREATE])
  @Test
  fun `import keys checks permissions on related keys`() {
    saveTestDataAndPrepare()

    performProjectAuthPost(
      "keys/import",
      mapOf(
        "keys" to listOf(mapOf("name" to "new_key")),
        "relatedKeysInOrder" to listOf(listOf(mapOf("keyName" to "new_key"), mapOf("keyName" to "first_key"))),
      ),
    ).andIsForbiddenFor(Scope.TRANSLATIONS_EDIT)
    keyService.find(testData.project.id, "new_key", null).assert.isNull()
  }

  private fun importOneKey(
    name: String,
    fields: Map<String, Any>,
  ) = mapOf("keys" to listOf(mapOf("name" to name) + fields))

  private fun saveTestDataAndPrepare() {
    testDataService.saveTestData(testData.root)
    userAccount = testData.user
    this.projectSupplier = { testData.project }
  }
}
