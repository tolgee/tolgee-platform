package io.tolgee.activity

import io.tolgee.activity.data.ActivityType
import io.tolgee.api.v2.controllers.batch.BatchJobTestBase
import io.tolgee.api.v2.controllers.v2ScreenshotController.AbstractV2ScreenshotControllerTest
import io.tolgee.fixtures.AuthorizedRequestFactory
import io.tolgee.fixtures.andIsCreated
import io.tolgee.fixtures.andIsOk
import io.tolgee.fixtures.generateImage
import io.tolgee.fixtures.mapResponseTo
import io.tolgee.fixtures.waitForNotThrowing
import io.tolgee.model.key.Key
import io.tolgee.testing.annotations.ProjectJWTAuthTestMethod
import io.tolgee.testing.assert
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.mock.web.MockMultipartFile
import org.springframework.mock.web.MockPart
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders

class ActivityLogDetailTest : AbstractV2ScreenshotControllerTest() {
  @Autowired
  lateinit var batchJobTestBase: BatchJobTestBase

  @Autowired
  lateinit var jdbcTemplate: JdbcTemplate

  private lateinit var keys: List<Key>

  private val testData get() = batchJobTestBase.testData
  private val keyIds get() = keys.map { it.id }
  private val czechId get() = testData.czechLanguage.id

  @BeforeEach
  fun setup() {
    batchJobTestBase.setup()
    keys = testData.addTranslationOperationData(KEY_COUNT)
    batchJobTestBase.saveAndPrepare(this)
  }

  @AfterEach
  fun cleanTestData() {
    testDataService.cleanTestData(testData.root)
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `machine translation logs every translated key`() {
    runBatch("machine-translate", "targetLanguageIds" to listOf(czechId))
    assertCountsMatchDetail(ActivityType.BATCH_MACHINE_TRANSLATE, "Translation" to KEY_COUNT)
    detail(ActivityType.BATCH_MACHINE_TRANSLATE, "Translation").forEach {
      it.old("text").assert.isNull()
      it.new("text").assert.isEqualTo("en translated with GOOGLE from en to cs")
      it.relations().assert.containsKeys("key", "language")
    }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `machine translation with the same result logs nothing`() {
    runBatch("machine-translate", "targetLanguageIds" to listOf(czechId))
    runBatch("machine-translate", "targetLanguageIds" to listOf(czechId))
    activities(ActivityType.BATCH_MACHINE_TRANSLATE).assert.hasSize(1)
    assertCountsMatchDetail(ActivityType.BATCH_MACHINE_TRANSLATE, "Translation" to KEY_COUNT)
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `machine translation counts only translations it changed`() {
    runBatch("machine-translate", "targetLanguageIds" to listOf(czechId))
    setTranslation("key1", "cs", "edited")
    runBatch("machine-translate", "targetLanguageIds" to listOf(czechId))
    assertCountsMatchDetail(ActivityType.BATCH_MACHINE_TRANSLATE, "Translation" to 1)
    detail(ActivityType.BATCH_MACHINE_TRANSLATE, "Translation")
      .single()
      .old("text")
      .assert
      .isEqualTo("edited")
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `auto translation logs one translation per target language`() {
    enableAutoTranslation()
    setTranslation("key1", "en", "changed")
    waitForNotThrowing(timeout = 20_000, pollTime = 500) {
      assertCountsMatchDetail(ActivityType.AUTO_TRANSLATE, "Translation" to 2)
      detail(ActivityType.AUTO_TRANSLATE, "Translation").map { it.new("text") }.assert.containsExactlyInAnyOrder(
        "changed translated with GOOGLE from en to cs",
        "changed translated with GOOGLE from en to de",
      )
    }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `batch state change logs the old and the new state`() {
    setTranslation("key1", "cs", "cs text")
    runBatch("set-translation-state", "languageIds" to listOf(czechId), "state" to "REVIEWED")
    assertCountsMatchDetail(ActivityType.BATCH_SET_TRANSLATION_STATE, "Translation" to KEY_COUNT)
    val reviewed =
      detail(ActivityType.BATCH_SET_TRANSLATION_STATE, "Translation").single {
        it.new("state") ==
          "REVIEWED"
      }
    reviewed.old("state").assert.isEqualTo("TRANSLATED")
    reviewed.keyName().assert.isEqualTo("key1")
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `copying translations logs the overwritten text`() {
    setTranslation("key1", "cs", "cs text")
    runBatch(
      "copy-translations",
      "sourceLanguageId" to testData.englishLanguage.id,
      "targetLanguageIds" to listOf(czechId),
    )
    assertCountsMatchDetail(ActivityType.BATCH_COPY_TRANSLATIONS, "Translation" to KEY_COUNT)
    detail(ActivityType.BATCH_COPY_TRANSLATIONS, "Translation")
      .map { it.old("text") to it.new("text") }
      .assert
      .contains("cs text" to "en", null to "en")
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `clearing translations logs the removed text`() {
    runBatch("clear-translations", "languageIds" to listOf(testData.englishLanguage.id))
    assertCountsMatchDetail(ActivityType.BATCH_CLEAR_TRANSLATIONS, "Translation" to KEY_COUNT)
    detail(ActivityType.BATCH_CLEAR_TRANSLATIONS, "Translation").forEach {
      it.old("text").assert.isEqualTo("en")
      it.new("text").assert.isNull()
    }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `tagging and untagging log the tag`() {
    runBatch("tag-keys", "tags" to listOf("new-tag"))
    assertCountsMatchDetail(ActivityType.BATCH_TAG_KEYS, "KeyMeta" to KEY_COUNT)
    detail(ActivityType.BATCH_TAG_KEYS, "KeyMeta").forEach { it.new("tags").assert.isEqualTo(listOf("new-tag")) }

    runBatch("untag-keys", "tags" to listOf("new-tag"))
    assertCountsMatchDetail(ActivityType.BATCH_UNTAG_KEYS, "KeyMeta" to KEY_COUNT)
    detail(ActivityType.BATCH_UNTAG_KEYS, "KeyMeta").forEach { it.old("tags").assert.isEqualTo(listOf("new-tag")) }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `namespace change logs every key`() {
    runBatch("set-keys-namespace", "namespace" to "new-namespace")
    assertCountsMatchDetail(ActivityType.BATCH_SET_KEYS_NAMESPACE, "Key" to KEY_COUNT, "Namespace" to 1)
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `deleting and restoring keys log every key`() {
    runBatch("delete-keys")
    assertCountsMatchDetail(ActivityType.KEY_SOFT_DELETE, "Key" to KEY_COUNT)
    detail(ActivityType.KEY_SOFT_DELETE, "Key")
      .map { it.description()["name"] }
      .assert
      .containsExactlyInAnyOrderElementsOf(keys.map { it.name })

    runBatch("restore-keys")
    assertCountsMatchDetail(ActivityType.BATCH_KEY_RESTORE, "Key" to KEY_COUNT)
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `import of new keys counts the created keys`() {
    importKeys((1..3).map { "imported$it" }, "imported text", "NEW")
    assertCountsMatchDetail(ActivityType.IMPORT, "Key" to 3, "Translation" to 3)
    assertImported(keys = 3, translations = 3)
    detail(ActivityType.IMPORT, "Key")
      .map { it.new("name") }
      .assert
      .containsExactly("imported1", "imported2", "imported3")
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `import to existing keys counts only translations`() {
    importKeys(keys.map { it.name }, "imported text", "OVERRIDE")
    assertCountsMatchDetail(ActivityType.IMPORT, "Translation" to KEY_COUNT)
    assertImported(keys = 0, translations = KEY_COUNT)
    detail(ActivityType.IMPORT, "Translation").forEach {
      it.old("text").assert.isEqualTo("en")
      it.new("text").assert.isEqualTo("imported text")
    }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `import does not count the keys it deletes as imported`() {
    val request =
      MockMvcRequestBuilders
        .multipart("/v2/projects/${project.id}/single-step-import")
        .file(MockMultipartFile("files", "en.json", "application/json", """{"key1": "changed"}""".toByteArray()))
    request.part(MockPart("params", """{"removeOtherKeys": true, "forceMode": "OVERRIDE"}""".toByteArray()))
    mvc.perform(AuthorizedRequestFactory.addToken(request)).andIsOk
    val importedKeyNames = setOf("key1")
    val deletedKeyNames = keys.map { it.name } + "a-key" - importedKeyNames
    detail(ActivityType.IMPORT, "Key")
      .map { it.old("name") }
      .assert
      .containsExactlyInAnyOrderElementsOf(deletedKeyNames)
    assertImported(keys = 0, translations = 1)
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `import of a key description logs it`() {
    val content = "# first description\nkey1=en\n"
    performProjectAuthMultipart(
      "import",
      listOf(MockMultipartFile("files", "en.properties", "text/plain", content.toByteArray())),
    ).andIsOk
    performProjectAuthPut("import/apply").andIsOk
    assertCountsMatchDetail(ActivityType.IMPORT, "KeyMeta" to 1)
    detail(ActivityType.IMPORT, "KeyMeta").single().let {
      it.new("description").assert.isEqualTo("first description")
      it.keyName().assert.isEqualTo("key1")
    }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `import of a screenshot only shows the screenshot with the first key using it`() {
    val imageId = imageUploadService.store(generateImage(), userAccount!!, null).id
    val screenshots = listOf(mapOf("uploadedImageId" to imageId))
    performProjectAuthPost(
      "keys/import-resolvable",
      mapOf(
        "keys" to
          listOf("key1", "key2").map {
            mapOf("name" to it, "translations" to emptyMap<String, Any>(), "screenshots" to screenshots)
          },
      ),
    ).andIsOk
    assertCountsMatchDetail(ActivityType.IMPORT, "Screenshot" to 1)
    detail(ActivityType.IMPORT, "Screenshot")
      .single()
      .keyName()
      .assert
      .isEqualTo("key1")
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `event without any change is not listed`() {
    saveRevisionWithoutChange(ActivityType.IMPORT)
    activities(ActivityType.IMPORT).assert.isEmpty()
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `import does not count entities of a branch that no longer exists`() {
    importKeys(listOf("new 1", "new 2"), "imported text", "NEW")
    jdbcTemplate
      .update(
        "update activity_modified_entity set branch_id = -1 where activity_revision_id = ? and entity_class = 'Key' " +
          "and modifications -> 'name' ->> 'new' = 'new 2'",
        latest(ActivityType.IMPORT)["revisionId"],
      ).assert
      .isEqualTo(1)
    val activity = latest(ActivityType.IMPORT)
    (activity["counts"] as Map<*, *>)["Key"].assert.isEqualTo(1)
    (activity["params"] as Map<*, *>)["KeyCount"].assert.isEqualTo(1)
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `branch merge and AI review are listed even without any change`() {
    listOf(ActivityType.BRANCH_MERGE, ActivityType.AI_REVIEW).forEach {
      saveRevisionWithoutChange(it)
      activities(it).assert.hasSize(1)
    }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `each comment change logs its old and new value`() {
    val created =
      performProjectAuthPost(
        "translations/create-comment",
        mapOf("keyId" to keyIds.first(), "languageId" to testData.englishLanguage.id, "text" to "first"),
      ).andIsCreated.andReturn().mapResponseTo<Map<String, Any?>>()
    val id = created.map("comment")["id"]
    val url = "translations/${created.map("translation")["id"]}/comments"
    latest(ActivityType.TRANSLATION_COMMENT_ADD)
      .inline("TranslationComment")
      .new("text")
      .assert
      .isEqualTo("first")

    performProjectAuthPut("$url/$id", mapOf("text" to "second", "state" to "NEEDS_RESOLUTION")).andIsOk
    latest(ActivityType.TRANSLATION_COMMENT_EDIT).inline("TranslationComment").let {
      it.old("text").assert.isEqualTo("first")
      it.new("text").assert.isEqualTo("second")
    }

    performProjectAuthPut("$url/$id/set-state/RESOLVED").andIsOk
    latest(ActivityType.TRANSLATION_COMMENT_SET_STATE)
      .inline("TranslationComment")
      .new("state")
      .assert
      .isEqualTo("RESOLVED")

    performProjectAuthDelete("$url/$id").andIsOk
    latest(ActivityType.TRANSLATION_COMMENT_DELETE)
      .inline("TranslationComment")
      .old("text")
      .assert
      .isEqualTo("second")
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `screenshots name their key`() {
    val key = keys.first()
    val id =
      performStoreScreenshot(project, key).andIsCreated.andReturn().mapResponseTo<Map<String, Any?>>()["id"]
    latest(ActivityType.SCREENSHOT_ADD)
      .inline("Screenshot")
      .keyName()
      .assert
      .isEqualTo(key.name)

    performProjectAuthDelete("keys/${key.id}/screenshots/$id").andIsOk
    latest(ActivityType.SCREENSHOT_DELETE)
      .inline("Screenshot")
      .keyName()
      .assert
      .isEqualTo(key.name)
  }

  private fun runBatch(
    operation: String,
    vararg params: Pair<String, Any?>,
  ) {
    batchJobTestBase.waitForJobCompleted(
      performProjectAuthPost("start-batch-job/$operation", mapOf("keyIds" to keyIds, *params)).andIsOk,
    )
  }

  private fun setTranslation(
    key: String,
    languageTag: String,
    text: String,
  ) {
    performProjectAuthPut("translations", mapOf("key" to key, "translations" to mapOf(languageTag to text))).andIsOk
  }

  private fun saveRevisionWithoutChange(type: ActivityType) {
    importKeys(listOf("key1"), "imported as $type", "OVERRIDE")
    val revisionId = latest(ActivityType.IMPORT)["revisionId"]
    jdbcTemplate.update("update activity_revision set type = ? where id = ?", type.name, revisionId)
    jdbcTemplate.update(
      "update activity_modified_entity set modifications = '{}' where activity_revision_id = ?",
      revisionId,
    )
  }

  private fun importKeys(
    names: List<String>,
    text: String,
    resolution: String,
  ) {
    val translations = mapOf("en" to mapOf("text" to text, "resolution" to resolution))
    performProjectAuthPost(
      "keys/import-resolvable",
      mapOf("keys" to names.map { mapOf("name" to it, "translations" to translations) }),
    ).andIsOk
  }

  private fun enableAutoTranslation() {
    performProjectAuthPut(
      "per-language-auto-translation-settings",
      listOf(mapOf("languageId" to null, "usingTranslationMemory" to false, "usingMachineTranslation" to true)),
    ).andIsOk
  }

  private fun assertCountsMatchDetail(
    type: ActivityType,
    vararg counts: Pair<String, Int>,
  ) {
    latest(type).counts().assert.isEqualTo(mapOf(*counts))
    getDetail(latest(type)["revisionId"])
      .groupingBy { it["entityClass"] }
      .eachCount()
      .assert
      .isEqualTo(mapOf(*counts))
  }

  private fun assertImported(
    keys: Int,
    translations: Int,
  ) {
    latest(ActivityType.IMPORT)
      .map("params")
      .assert
      .isEqualTo(mapOf("KeyCount" to keys, "TranslationCount" to translations))
  }

  private fun detail(
    type: ActivityType,
    entityClass: String,
  ) = getDetail(latest(type)["revisionId"]).filter { it["entityClass"] == entityClass }

  private fun getDetail(revisionId: Any?): List<Map<String, Any?>> {
    val url = "activity/revisions/$revisionId/modified-entities?size=$DETAIL_PAGE_SIZE"
    return generateSequence(0) { it + 1 }
      .map { getEmbedded("$url&page=$it", "modifiedEntities") }
      .takeWhile { it.isNotEmpty() }
      .toList()
      .flatten()
  }

  private fun latest(type: ActivityType): Map<String, Any?> {
    val activities = activities(type)
    activities.assert.isNotEmpty
    return activities.first()
  }

  private fun activities(type: ActivityType): List<Map<String, Any?>> =
    getEmbedded("activity?size=100&sort=timestamp,desc", "activities").filter { it["type"] == type.name }

  private fun getEmbedded(
    url: String,
    name: String,
  ): List<Map<String, Any?>> {
    val body = performProjectAuthGet(url).andIsOk.andReturn().mapResponseTo<Map<String, Any?>>()
    return body.map("_embedded")[name].asListOfMaps()
  }

  private fun Map<String, Any?>.counts() = map("counts")

  private fun Map<String, Any?>.description() = map("description")

  private fun Map<String, Any?>.old(field: String) = map("modifications").map(field)["old"]

  private fun Map<String, Any?>.new(field: String) = map("modifications").map(field)["new"]

  private fun Map<String, Any?>.keyName() = relations().map("key").map("data")["name"]

  private fun Map<String, Any?>.relations() = map("relations")

  private fun Map<String, Any?>.inline(entityClass: String) =
    map("modifiedEntities")[entityClass].asListOfMaps().single()

  @Suppress("UNCHECKED_CAST")
  private fun Map<String, Any?>.map(name: String) = this[name] as Map<String, Any?>? ?: mapOf()

  @Suppress("UNCHECKED_CAST")
  private fun Any?.asListOfMaps() = this as List<Map<String, Any?>>? ?: listOf()

  companion object {
    private const val KEY_COUNT = 25
    private const val DETAIL_PAGE_SIZE = 10
  }
}
