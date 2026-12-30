package io.tolgee.api.v2.controllers.v2KeyController

import io.tolgee.ActivityTestUtil
import io.tolgee.Metrics
import io.tolgee.ProjectAuthControllerTest
import io.tolgee.constants.Message
import io.tolgee.development.testDataBuilder.data.KeysTestData
import io.tolgee.dtos.RelatedKeyDto
import io.tolgee.dtos.request.KeyInScreenshotPositionDto
import io.tolgee.dtos.request.key.ComplexEditKeyDto
import io.tolgee.dtos.request.key.KeyScreenshotDto
import io.tolgee.exceptions.FileStoreException
import io.tolgee.fixtures.andAssertThatJson
import io.tolgee.fixtures.andHasErrorMessage
import io.tolgee.fixtures.andIsBadRequest
import io.tolgee.fixtures.andIsForbidden
import io.tolgee.fixtures.andIsForbiddenFor
import io.tolgee.fixtures.andIsOk
import io.tolgee.fixtures.andPrettyPrint
import io.tolgee.fixtures.generateImage
import io.tolgee.fixtures.isValidId
import io.tolgee.fixtures.node
import io.tolgee.fixtures.waitForNotThrowing
import io.tolgee.model.enums.AssignableTranslationState
import io.tolgee.model.enums.Scope
import io.tolgee.model.enums.TranslationState
import io.tolgee.model.key.KeyMeta
import io.tolgee.model.key.KeyUsageContextItem
import io.tolgee.model.translation.Translation
import io.tolgee.service.ImageUploadService
import io.tolgee.service.bigMeta.BigMetaService
import io.tolgee.service.key.KeyMetaService
import io.tolgee.testing.annotations.ProjectApiKeyAuthTestMethod
import io.tolgee.testing.annotations.ProjectJWTAuthTestMethod
import io.tolgee.testing.assert
import io.tolgee.testing.assertions.Assertions.assertThat
import org.hibernate.exception.LockAcquisitionException
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.mockito.kotlin.any
import org.mockito.kotlin.doAnswer
import org.mockito.kotlin.whenever
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.core.io.InputStreamSource
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean
import org.springframework.test.web.servlet.ResultActions
import java.math.BigDecimal
import java.sql.SQLException
import java.util.concurrent.atomic.AtomicBoolean

@SpringBootTest
@AutoConfigureMockMvc
class KeyControllerComplexEditTest : ProjectAuthControllerTest("/v2/projects/") {
  lateinit var testData: KeysTestData

  @Autowired
  lateinit var bigMetaService: BigMetaService

  @Autowired
  @MockitoSpyBean
  lateinit var keyMetaServiceSpy: KeyMetaService

  @Autowired
  lateinit var activityUtil: ActivityTestUtil

  @Autowired
  lateinit var metrics: Metrics

  val screenshotFile: InputStreamSource by lazy {
    generateImage(2000, 3000)
  }

  @BeforeEach
  fun setup() {
    testData = KeysTestData()
    testData.projectBuilder.addCzech()
    testDataService.saveTestData(testData.root)
    userAccount = testData.user
    this.projectSupplier = { testData.project }
  }

  @ProjectApiKeyAuthTestMethod(
    scopes = [
      Scope.TRANSLATIONS_EDIT,
    ],
  )
  @Test
  fun `complex edit validates change state permissions`() {
    performProjectAuthPut(
      "keys/${testData.keyWithReferences.id}/complex-update",
      ComplexEditKeyDto(
        name = testData.keyWithReferences.name,
        translations = mapOf("en" to "EN", "de" to "DE"),
        states = mapOf("en" to AssignableTranslationState.REVIEWED),
      ),
    ).andIsForbiddenFor(Scope.TRANSLATIONS_STATE_EDIT)
  }

  @ProjectApiKeyAuthTestMethod(
    scopes = [
      Scope.KEYS_CREATE,
      Scope.TRANSLATIONS_EDIT,
      Scope.TRANSLATIONS_STATE_EDIT,
    ],
  )
  @Test
  fun `complex edit modifies state`() {
    // new translation
    doUpdateAndVerifyStates(
      translations = mapOf("en" to "EN", "de" to "DE"),
      states = mapOf("en" to AssignableTranslationState.REVIEWED),
      statesToVerify = mapOf("en" to TranslationState.REVIEWED, "de" to TranslationState.TRANSLATED),
    )

    // existing translation
    doUpdateAndVerifyStates(
      translations = mapOf("en" to "EN", "de" to "DE"),
      states = mapOf("de" to AssignableTranslationState.REVIEWED),
      statesToVerify = mapOf("en" to TranslationState.REVIEWED, "de" to TranslationState.REVIEWED),
    )

    doUpdateAndVerifyStates(
      translations = mapOf("cs" to "CS"),
      states = mapOf(),
      statesToVerify =
        mapOf(
          "cs" to TranslationState.TRANSLATED,
          "en" to TranslationState.REVIEWED,
          "de" to TranslationState.REVIEWED,
        ),
    )

    doUpdateAndVerifyStates(
      translations = mapOf("en" to "Test", "cs" to "Test"),
      states = mapOf("en" to AssignableTranslationState.REVIEWED, "cs" to AssignableTranslationState.REVIEWED),
      statesToVerify =
        mapOf(
          "cs" to TranslationState.REVIEWED,
          "en" to TranslationState.REVIEWED,
          // we modified the base, so it resets the state for the value, which is not modified
          "de" to TranslationState.TRANSLATED,
        ),
    )
  }

  @ProjectApiKeyAuthTestMethod(
    scopes = [
      Scope.KEYS_CREATE,
      Scope.TRANSLATIONS_EDIT,
      Scope.TRANSLATIONS_STATE_EDIT,
    ],
  )
  @Test
  fun `complex edit modifies state correctly when new translation created`() {
    doUpdateAndVerifyStates(
      translations = mapOf("en" to "Test", "cs" to "Test"),
      states = mapOf("en" to AssignableTranslationState.REVIEWED, "cs" to AssignableTranslationState.REVIEWED),
      statesToVerify =
        mapOf(
          "cs" to TranslationState.REVIEWED,
          "en" to TranslationState.REVIEWED,
        ),
    )

    doUpdateAndVerifyStates(
      translations = mapOf("en" to "Test", "cs" to "Test", "de" to "Hello"),
      states =
        mapOf(
          "en" to AssignableTranslationState.REVIEWED,
          "cs" to AssignableTranslationState.REVIEWED,
          "de" to AssignableTranslationState.REVIEWED,
        ),
      statesToVerify =
        mapOf(
          "cs" to TranslationState.REVIEWED,
          "en" to TranslationState.REVIEWED,
          "de" to TranslationState.REVIEWED,
        ),
    )
  }

  private fun doUpdateAndVerifyStates(
    translations: Map<String, String>,
    states: Map<String, AssignableTranslationState>,
    statesToVerify: Map<String, TranslationState>,
  ) {
    doUpdate(translations, states)
    verifyStates(statesToVerify)
  }

  private fun verifyStates(statesToVerify: Map<String, TranslationState>) {
    executeInNewTransaction {
      val key = keyService.get(testData.keyWithReferences.id)
      assertThat(key).isNotNull
      statesToVerify.forEach {
        val state = key.translations.find { translation -> translation.language.tag == it.key }!!.state
        assertThat(state)
          .describedAs("State for ${it.key} is not ${it.value}")
          .isEqualTo(it.value)
      }
    }
  }

  private fun doUpdate(
    translations: Map<String, String>,
    states: Map<String, AssignableTranslationState>,
  ) {
    performProjectAuthPut(
      "keys/${testData.keyWithReferences.id}/complex-update",
      ComplexEditKeyDto(
        name = "key_with_referecnces",
        translations = translations,
        states = states,
      ),
    ).andIsOk
  }

  @ProjectApiKeyAuthTestMethod(
    scopes = [
      Scope.KEYS_EDIT,
      Scope.TRANSLATIONS_EDIT,
      Scope.SCREENSHOTS_UPLOAD,
      Scope.SCREENSHOTS_DELETE,
    ],
  )
  @Test
  fun `updates key with translations and tags and screenshots`() {
    val keyName = "super_key"

    val screenshotImages = (1..3).map { imageUploadService.store(screenshotFile, userAccount!!, null) }
    val screenshotImageIds = screenshotImages.map { it.id }
    performProjectAuthPut(
      "keys/${testData.keyWithReferences.id}/complex-update",
      ComplexEditKeyDto(
        name = keyName,
        translations = mapOf("en" to "EN", "de" to "DE"),
        tags = listOf("tag", "tag2"),
        description = "What a cool key!",
        screenshotUploadedImageIds = screenshotImageIds,
        screenshotIdsToDelete = listOf(testData.screenshot.id),
      ),
    ).andIsOk.andAssertThatJson {
      node("id").isValidId
      node("name").isEqualTo(keyName)
      node("description").isEqualTo("What a cool key!")
      node("tags") {
        isArray.hasSize(2)
        node("[0]") {
          node("id").isValidId
          node("name").isEqualTo("tag")
        }
        node("[1]") {
          node("id").isValidId
          node("name").isEqualTo("tag2")
        }
      }
      node("translations") {
        node("en") {
          node("id").isValidId
          node("text").isEqualTo("EN")
          node("state").isEqualTo("TRANSLATED")
        }
        node("de") {
          node("id").isValidId
          node("text").isEqualTo("DE")
          node("state").isEqualTo("TRANSLATED")
        }
      }
      node("screenshots") {
        isArray.hasSize(3)
        node("[1]") {
          node("id").isNumber.isGreaterThan(BigDecimal(0))
          node("filename").isString.endsWith(".png").hasSizeGreaterThan(20)
        }
      }
    }

    assertThat(tagService.find(project, "tag")).isNotNull
    assertThat(tagService.find(project, "tag2")).isNotNull

    val key = keyService.get(project.id, keyName, null)
    assertThat(tagService.getTagsForKeyIds(listOf(key.id))[key.id]).hasSize(2)
    assertThat(translationService.find(key, testData.english).get().text).isEqualTo("EN")

    val screenshots = screenshotService.findAll(key)
    screenshots.forEach {
      fileStorage.readFile("screenshots/${it.filename}").isNotEmpty()
    }
    assertThat(screenshots).hasSize(3)
    assertThat(imageUploadService.find(screenshotImageIds)).hasSize(0)

    assertThrows<FileStoreException> {
      screenshotImages.forEach {
        fileStorage.readFile(
          "${ImageUploadService.UPLOADED_IMAGES_STORAGE_FOLDER_NAME}/${it.filenameWithExtension}",
        )
      }
    }
  }

  @ProjectApiKeyAuthTestMethod(
    scopes = [
      Scope.TRANSLATIONS_EDIT,
    ],
  )
  @Test
  fun `can modify permitted language translations`() {
    this.userAccount = testData.enOnlyUserAccount
    performProjectAuthPut(
      "keys/${testData.firstKey.id}/complex-update",
      ComplexEditKeyDto(
        name = testData.firstKey.name,
        translations = mapOf("en" to "Oh yes!"),
        tags = listOf(),
      ),
    ).andIsOk
  }

  @ProjectApiKeyAuthTestMethod(
    scopes = [
      Scope.TRANSLATIONS_EDIT,
    ],
  )
  @Test
  fun `stores big meta`() {
    this.userAccount = testData.enOnlyUserAccount
    val thirdKey = testData.addThirdKey()
    testDataService.saveTestData(testData.root)
    verifyKeysDistancesStoredAsynchronously {
      performProjectAuthPut(
        "keys/${testData.firstKey.id}/complex-update",
        ComplexEditKeyDto(
          name = testData.firstKey.name,
          relatedKeysInOrder =
            mutableListOf(
              RelatedKeyDto(null, testData.firstKey.name),
              RelatedKeyDto(null, testData.secondKey.name),
              RelatedKeyDto(null, thirdKey.name),
            ),
        ),
      ).andIsOk
    }
    bigMetaService.getCloseKeyIds(testData.firstKey.id).assert.hasSize(2)
  }

  @Test
  @ProjectApiKeyAuthTestMethod(
    scopes = [
      Scope.KEYS_EDIT,
      Scope.TRANSLATIONS_EDIT,
      Scope.SCREENSHOTS_UPLOAD,
      Scope.SCREENSHOTS_DELETE,
    ],
  )
  fun `updates key screenshots with meta`() {
    val keyName = "super_key"

    val screenshotImages = (1..3).map { imageUploadService.store(screenshotFile, userAccount!!, null) }
    performProjectAuthPut(
      "keys/${testData.keyWithReferences.id}/complex-update",
      ComplexEditKeyDto(
        name = keyName,
        translations = mapOf("en" to "EN", "de" to "DE"),
        tags = listOf("tag", "tag2"),
        screenshotIdsToDelete = listOf(testData.screenshot.id),
        screenshotsToAdd =
          screenshotImages.map {
            KeyScreenshotDto().apply {
              text = "text"
              uploadedImageId = it.id
              description = "Checkout page"
              positions =
                listOf(
                  KeyInScreenshotPositionDto().apply {
                    x = 100
                    y = 120
                    width = 200
                    height = 300
                  },
                )
            }
          },
      ),
    ).andIsOk.andPrettyPrint.andAssertThatJson {
      node("screenshots") {
        isArray.hasSize(3)
        node("[1]") {
          node("id").isNumber.isGreaterThan(BigDecimal(0))
          node("filename").isString.endsWith(".png").hasSizeGreaterThan(20)
          node("description").isEqualTo("Checkout page")
          node("keyReferences") {
            isArray
            node("[0]") {
              node("keyId").isValidId
              node("position") {
                node("x").isEqualTo(71)
                node("y").isEqualTo(85)
                node("width").isEqualTo(141)
                node("height").isEqualTo(212)
              }
              node("keyName").isEqualTo("super_key")
              node("keyNamespace").isEqualTo(null)
              node("originalText").isEqualTo("text")
            }
          }
        }
      }
    }

    executeInNewTransaction {
      val key = keyService.get(project.id, keyName, null)
      val screenshots = screenshotService.findAll(key)
      screenshots.forEach {
        fileStorage.readFile("screenshots/${it.filename}").isNotEmpty()
      }
      assertThat(screenshots).hasSize(3)
      assertThat(
        imageUploadService.find(screenshotImages.map { it.id }),
      ).hasSize(0)
      screenshots.forEach {
        val position = it.keyScreenshotReferences[0].positions!![0]
        assertThat(position.x).isEqualTo(71)
        assertThat(position.y).isEqualTo(85)
        assertThat(position.width).isEqualTo(141)
        assertThat(position.height).isEqualTo(212)
      }
    }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `complex edit updates description only`() {
    performProjectAuthPut(
      "keys/${testData.keyWithReferences.id}/complex-update",
      ComplexEditKeyDto(
        name = testData.keyWithReferences.name,
        description = "Changed!",
      ),
    ).andIsOk

    executeInNewTransaction {
      keyService.get(testData.keyWithReferences.id).let {
        assertThat(it.keyMeta!!.description).isEqualTo("Changed!")
      }
    }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `a retried complex edit stores its changes and one activity revision`() {
    var commitFailed: AtomicBoolean? = null
    doAnswer { invocation ->
      val result = invocation.callRealMethod()
      if (commitFailed == null) {
        commitFailed = activityUtil.failCommitOnceAfterActivityStored()
      }
      result
    }.whenever(keyMetaServiceSpy).getOrCreateForKey(any())
    val lastRevisionBefore = executeInNewTransaction { activityUtil.getLastRevision()?.id ?: 0L }

    performProjectAuthPut(
      "keys/${testData.keyWithReferences.id}/complex-update",
      ComplexEditKeyDto(
        name = testData.keyWithReferences.name,
        description = "Changed after retry",
        translations = mapOf("en" to "Translated after retry"),
      ),
    ).andIsOk

    assertThat(commitFailed?.get()).isTrue
    executeInNewTransaction {
      val revisions = activityUtil.findRevisionsAfter(lastRevisionBefore)
      assertThat(revisions).hasSize(1)
      assertThat(revisions.single().modifiedEntities.filter { it.entityClass == KeyMeta::class.simpleName }).hasSize(1)
      assertThat(
        revisions.single().modifiedEntities.filter { it.entityClass == Translation::class.simpleName },
      ).hasSize(1)
      assertThat(keyService.get(testData.keyWithReferences.id).keyMeta!!.description).isEqualTo("Changed after retry")
      val enTexts =
        entityManager
          .createQuery(
            "select t.text from Translation t where t.key.id = :keyId and t.language.tag = 'en'",
            String::class.java,
          ).setParameter("keyId", testData.keyWithReferences.id)
          .resultList
      assertThat(enTexts).containsExactly("Translated after retry")
    }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `a complex edit retried before it stores big meta stores it on the retry`() {
    val thirdKey = testData.addThirdKey()
    testDataService.saveTestData(testData.root)
    var attempts = 0
    doAnswer { invocation ->
      attempts++
      if (attempts == 1) {
        throw LockAcquisitionException("simulated", SQLException("could not serialize access", "40001"))
      }
      invocation.callRealMethod()
    }.whenever(keyMetaServiceSpy).getOrCreateForKey(any())

    performProjectAuthPut(
      "keys/${testData.firstKey.id}/complex-update",
      ComplexEditKeyDto(
        name = testData.firstKey.name,
        description = "Changed after retry",
        relatedKeysInOrder =
          mutableListOf(
            RelatedKeyDto(null, testData.firstKey.name),
            RelatedKeyDto(null, testData.secondKey.name),
            RelatedKeyDto(null, thirdKey.name),
          ),
      ),
    ).andIsOk

    assertThat(attempts).isEqualTo(2)
    waitForNotThrowing(pollTime = 50, timeout = 2000) {
      bigMetaService.getCloseKeyIds(testData.firstKey.id).assert.hasSize(2)
    }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `validates description length`() {
    performProjectAuthPut(
      "keys/${testData.keyWithReferences.id}/complex-update",
      ComplexEditKeyDto(
        name = testData.keyWithReferences.name,
        description = "a".repeat(2001),
      ),
    ).andIsBadRequest
  }

  @ProjectApiKeyAuthTestMethod(
    scopes = [
      Scope.KEYS_EDIT,
    ],
  )
  @Test
  fun `updates isPlural`() {
    performIsPluralModification().andIsOk.andAssertThatJson {
      node("isPlural").isEqualTo(true)
    }
  }

  @ProjectApiKeyAuthTestMethod(
    scopes = [
      Scope.TRANSLATIONS_EDIT,
    ],
  )
  @Test
  fun `checks for KEY_EDIT permissions when updating isPlural`() {
    performFirstKeyEdit(
      ComplexEditKeyDto(name = testData.firstKey.name, isPlural = true),
    ).andIsForbiddenFor(Scope.KEYS_EDIT)
  }

  @ProjectApiKeyAuthTestMethod(
    scopes = [
      Scope.TRANSLATIONS_EDIT,
    ],
  )
  @Test
  fun `empty description on key without description is not a key edit`() {
    performProjectAuthPut(
      "keys/${testData.firstKey.id}/complex-update",
      ComplexEditKeyDto(
        name = testData.firstKey.name,
        description = "",
        translations = mapOf("en" to "EN"),
      ),
    ).andIsOk
  }

  @ProjectApiKeyAuthTestMethod(
    scopes = [
      Scope.TRANSLATIONS_EDIT,
    ],
  )
  @Test
  fun `checks permissions on custom values change`() {
    performFirstKeyEdit(
      ComplexEditKeyDto(name = testData.firstKey.name, custom = mapOf("custom" to "value")),
    ).andIsForbiddenFor(Scope.KEYS_EDIT)
  }

  @ProjectApiKeyAuthTestMethod(
    scopes = [
      Scope.KEYS_EDIT,
    ],
  )
  @Test
  fun `stores custom values change`() {
    performProjectAuthPut(
      "keys/${testData.firstKey.id}/complex-update",
      ComplexEditKeyDto(
        name = testData.firstKey.name,
        custom = mapOf("custom" to "value"),
      ),
    ).andIsOk

    executeInNewTransaction {
      keyService.get(testData.firstKey.id).let {
        assertThat(it.keyMeta!!.custom).isEqualTo(mapOf("custom" to "value"))
      }
    }
  }

  @ProjectApiKeyAuthTestMethod(
    scopes = [
      Scope.KEYS_EDIT,
    ],
  )
  @Test
  fun `validates custom values`() {
    performProjectAuthPut(
      "keys/${testData.firstKey.id}/complex-update",
      ComplexEditKeyDto(
        name = testData.firstKey.name,
        custom = mapOf("custom" to (0..5000).joinToString("") { "a" }),
      ),
    ).andIsBadRequest.andHasErrorMessage(Message.CUSTOM_VALUES_JSON_TOO_LONG)
  }

  private fun performIsPluralModification(): ResultActions {
    val keyName = "super_key"

    return performProjectAuthPut(
      "keys/${testData.keyWithReferences.id}/complex-update",
      ComplexEditKeyDto(
        name = keyName,
        isPlural = true,
      ),
    )
  }

  @ProjectJWTAuthTestMethod
  @Test
  fun `changing char limit succeeds even with longer existing translations`() {
    // First, set a long translation on the key
    performProjectAuthPut(
      "keys/${testData.firstKey.id}/complex-update",
      ComplexEditKeyDto(
        name = testData.firstKey.name,
        translations = mapOf("en" to "This is a very long translation that exceeds any small limit"),
      ),
    ).andIsOk

    // Now change maxCharLimit to a small value without modifying translations
    performProjectAuthPut(
      "keys/${testData.firstKey.id}/complex-update",
      ComplexEditKeyDto(
        name = testData.firstKey.name,
        maxCharLimit = 10,
      ),
    ).andIsOk

    // Verify the limit was set
    executeInNewTransaction {
      val key = keyService.get(testData.firstKey.id)
      assertThat(key.maxCharLimit).isEqualTo(10)
    }
  }

  private fun verifyKeysDistancesStoredAsynchronously(storeBigMeta: () -> ResultActions) {
    val synMetricBefore = metrics.bigMetaStoringTimer.count()
    val asynMetricBefore = metrics.bigMetaStoringAsyncTimer.count()
    storeBigMeta()
    assertThat(metrics.bigMetaStoringTimer.count()).isEqualTo(synMetricBefore + 1)
    waitForNotThrowing(pollTime = 50, timeout = 2000) {
      assertThat(metrics.bigMetaStoringAsyncTimer.count()).isEqualTo(asynMetricBefore + 1)
    }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `complex edit stores usage context and the key endpoint returns it`() {
    performProjectAuthPut(
      "keys/${testData.firstKey.id}/complex-update",
      ComplexEditKeyDto(
        name = testData.firstKey.name,
        usageContext = listOf(KeyUsageContextItem("CheckoutSummary", "Order total box")),
      ),
    ).andIsOk.andAssertThatJson {
      node("usageContext[0].component").isEqualTo("CheckoutSummary")
    }

    performProjectAuthGet("keys/${testData.firstKey.id}").andIsOk.andAssertThatJson {
      node("usageContext[0].component").isEqualTo("CheckoutSummary")
      node("usageContext[0].description").isEqualTo("Order total box")
    }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `complex edit keeps usage context when it is not sent and clears it with an empty list`() {
    val usageContext = listOf(KeyUsageContextItem("CheckoutSummary", "Order total box"))
    performProjectAuthPut(
      "keys/${testData.firstKey.id}/complex-update",
      ComplexEditKeyDto(name = testData.firstKey.name, usageContext = usageContext),
    ).andIsOk

    performProjectAuthPut(
      "keys/${testData.firstKey.id}/complex-update",
      ComplexEditKeyDto(name = testData.firstKey.name, description = "Changed"),
    ).andIsOk
    executeInNewTransaction {
      keyService
        .get(testData.firstKey.id)
        .keyMeta!!
        .usageContext.assert
        .isEqualTo(usageContext)
    }

    performProjectAuthPut(
      "keys/${testData.firstKey.id}/complex-update",
      ComplexEditKeyDto(name = testData.firstKey.name, description = "Changed", usageContext = listOf()),
    ).andIsOk
    executeInNewTransaction {
      keyService
        .get(testData.firstKey.id)
        .keyMeta!!
        .usageContext.assert
        .isNull()
    }
  }

  @ProjectApiKeyAuthTestMethod(
    scopes = [
      Scope.TRANSLATIONS_EDIT,
    ],
  )
  @Test
  fun `checks permissions on usage context change`() {
    performFirstKeyEdit(
      ComplexEditKeyDto(
        name = testData.firstKey.name,
        usageContext = listOf(KeyUsageContextItem("CheckoutSummary", "Order total box")),
      ),
    ).andIsForbiddenFor(Scope.KEYS_EDIT)
  }

  @ProjectApiKeyAuthTestMethod(scopes = [Scope.TRANSLATIONS_EDIT])
  @Test
  fun `checks permissions on key rename`() {
    performFirstKeyEdit(ComplexEditKeyDto(name = "renamed")).andIsForbiddenFor(Scope.KEYS_EDIT)
  }

  @ProjectApiKeyAuthTestMethod(scopes = [Scope.TRANSLATIONS_EDIT])
  @Test
  fun `checks permissions on namespace change`() {
    projectService.save(projectService.get(project.id).apply { useNamespaces = true })
    performFirstKeyEdit(
      ComplexEditKeyDto(name = testData.firstKey.name, namespace = "ns"),
    ).andIsForbiddenFor(Scope.KEYS_EDIT)
  }

  @ProjectApiKeyAuthTestMethod(scopes = [Scope.TRANSLATIONS_EDIT])
  @Test
  fun `checks permissions on description change`() {
    performFirstKeyEdit(
      ComplexEditKeyDto(name = testData.firstKey.name, description = "New description"),
    ).andIsForbiddenFor(Scope.KEYS_EDIT)
  }

  @ProjectApiKeyAuthTestMethod(scopes = [Scope.TRANSLATIONS_EDIT])
  @Test
  fun `checks permissions on max char limit change`() {
    performFirstKeyEdit(
      ComplexEditKeyDto(name = testData.firstKey.name, maxCharLimit = 10),
    ).andIsForbiddenFor(Scope.KEYS_EDIT)
  }

  @ProjectApiKeyAuthTestMethod(scopes = [Scope.TRANSLATIONS_EDIT])
  @Test
  fun `checks permissions on tags change`() {
    performFirstKeyEdit(
      ComplexEditKeyDto(name = testData.firstKey.name, tags = listOf("new-tag")),
    ).andIsForbiddenFor(Scope.KEYS_EDIT)
  }

  @ProjectApiKeyAuthTestMethod(scopes = [Scope.KEYS_EDIT, Scope.SCREENSHOTS_DELETE])
  @Test
  fun `checks permissions on adding a screenshot`() {
    val image = imageUploadService.store(screenshotFile, userAccount!!, null)
    performFirstKeyEdit(
      ComplexEditKeyDto(
        name = testData.firstKey.name,
        screenshotsToAdd = listOf(KeyScreenshotDto(uploadedImageId = image.id)),
      ),
    ).andIsForbiddenFor(Scope.SCREENSHOTS_UPLOAD)
  }

  @ProjectApiKeyAuthTestMethod(scopes = [Scope.KEYS_EDIT, Scope.SCREENSHOTS_DELETE])
  @Test
  fun `checks permissions on adding a screenshot by its deprecated uploaded image id`() {
    val image = imageUploadService.store(screenshotFile, userAccount!!, null)
    performFirstKeyEdit(
      ComplexEditKeyDto(name = testData.firstKey.name, screenshotUploadedImageIds = listOf(image.id)),
    ).andIsForbiddenFor(Scope.SCREENSHOTS_UPLOAD)
  }

  @ProjectApiKeyAuthTestMethod(scopes = [Scope.BATCH_JOBS_VIEW])
  @Test
  fun `denies an update without changes without keys view`() {
    performFirstKeyEdit(ComplexEditKeyDto(name = testData.firstKey.name)).andIsForbidden
  }

  @ProjectApiKeyAuthTestMethod(scopes = [Scope.KEYS_EDIT])
  @Test
  fun `response omits screenshots without screenshots view`() {
    performNoopEditOfKeyWithScreenshot().andIsOk.andAssertThatJson { node("screenshots").isArray.isEmpty() }
  }

  @ProjectApiKeyAuthTestMethod(scopes = [Scope.KEYS_EDIT, Scope.SCREENSHOTS_VIEW])
  @Test
  fun `response contains screenshots with screenshots view`() {
    performNoopEditOfKeyWithScreenshot().andIsOk.andAssertThatJson { node("screenshots").isArray.hasSize(1) }
  }

  @ProjectApiKeyAuthTestMethod(scopes = [Scope.KEYS_EDIT, Scope.TRANSLATIONS_VIEW])
  @Test
  fun `checks permissions on translations`() {
    performFirstKeyEdit(
      ComplexEditKeyDto(name = testData.firstKey.name, translations = mapOf("en" to "changed")),
    ).andIsForbiddenFor(Scope.TRANSLATIONS_EDIT)
  }

  @ProjectApiKeyAuthTestMethod(scopes = [Scope.KEYS_EDIT, Scope.SCREENSHOTS_UPLOAD])
  @Test
  fun `checks permissions on removing a screenshot`() {
    performProjectAuthPut(
      "keys/${testData.keyWithReferences.id}/complex-update",
      ComplexEditKeyDto(
        name = testData.keyWithReferences.name,
        screenshotIdsToDelete = listOf(testData.screenshot.id),
      ),
    ).andIsForbiddenFor(Scope.SCREENSHOTS_DELETE)
  }

  @ProjectApiKeyAuthTestMethod(scopes = [Scope.KEYS_EDIT])
  @Test
  fun `checks permissions on related keys`() {
    performFirstKeyEdit(
      ComplexEditKeyDto(
        name = testData.firstKey.name,
        relatedKeysInOrder =
          mutableListOf(
            RelatedKeyDto(null, testData.firstKey.name),
            RelatedKeyDto(null, testData.secondKey.name),
          ),
      ),
    ).andIsForbiddenFor(Scope.TRANSLATIONS_EDIT)
  }

  private fun performNoopEditOfKeyWithScreenshot(): ResultActions =
    performProjectAuthPut(
      "keys/${testData.keyWithReferences.id}/complex-update",
      ComplexEditKeyDto(name = testData.keyWithReferences.name),
    )

  private fun performFirstKeyEdit(dto: ComplexEditKeyDto): ResultActions =
    performProjectAuthPut("keys/${testData.firstKey.id}/complex-update", dto)
}
