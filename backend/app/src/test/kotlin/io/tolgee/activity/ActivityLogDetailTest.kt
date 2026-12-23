package io.tolgee.activity

import io.tolgee.activity.data.ActivityType
import io.tolgee.api.v2.controllers.batch.BatchJobTestBase
import io.tolgee.api.v2.controllers.v2ScreenshotController.AbstractV2ScreenshotControllerTest
import io.tolgee.fixtures.andIsCreated
import io.tolgee.fixtures.andIsOk
import io.tolgee.fixtures.mapResponseTo
import io.tolgee.fixtures.waitForNotThrowing
import io.tolgee.model.key.Key
import io.tolgee.testing.annotations.ProjectJWTAuthTestMethod
import io.tolgee.testing.assert
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.mock.web.MockMultipartFile

/** Checks that the activity list and the activity detail, as the API returns them, tell the same story. */
class ActivityLogDetailTest : AbstractV2ScreenshotControllerTest() {
  @Autowired
  lateinit var batchJobTestBase: BatchJobTestBase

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
  fun `machine translation`() {
    runBatch("machine-translate", "targetLanguageIds" to listOf(czechId))
    assertCountsAndDetail(ActivityType.BATCH_MACHINE_TRANSLATE, "Translation", KEY_COUNT).forEach {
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
    assertCountsAndDetail(ActivityType.BATCH_MACHINE_TRANSLATE, "Translation", KEY_COUNT)
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `machine translation counts only translations it changed`() {
    runBatch("machine-translate", "targetLanguageIds" to listOf(czechId))
    setTranslation("key1", "cs", "edited")
    runBatch("machine-translate", "targetLanguageIds" to listOf(czechId))
    val modified = assertCountsAndDetail(ActivityType.BATCH_MACHINE_TRANSLATE, "Translation", 1)
    modified
      .single()
      .old("text")
      .assert
      .isEqualTo("edited")
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `auto translation`() {
    enableAutoTranslation()
    setTranslation("key1", "en", "changed")
    waitForNotThrowing(timeout = 20_000, pollTime = 500) {
      val modified = assertCountsAndDetail(ActivityType.AUTO_TRANSLATE, "Translation", 2)
      modified.map { it.new("text") }.assert.containsExactlyInAnyOrder(
        "changed translated with GOOGLE from en to cs",
        "changed translated with GOOGLE from en to de",
      )
    }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `state change, copy and clear`() {
    setTranslation("key1", "cs", "cs text")

    runBatch("set-translation-state", "languageIds" to listOf(czechId), "state" to "REVIEWED")
    assertCountsAndDetail(ActivityType.BATCH_SET_TRANSLATION_STATE, "Translation", KEY_COUNT)
      .single { it.old("state") == "TRANSLATED" }
      .let {
        it.old("state").assert.isEqualTo("TRANSLATED")
        it.new("state").assert.isEqualTo("REVIEWED")
      }

    runBatch(
      "copy-translations",
      "sourceLanguageId" to testData.englishLanguage.id,
      "targetLanguageIds" to listOf(czechId),
    )
    assertCountsAndDetail(ActivityType.BATCH_COPY_TRANSLATIONS, "Translation", KEY_COUNT)
      .map { it.old("text") to it.new("text") }
      .assert
      .contains("cs text" to "en", null to "en")

    runBatch("clear-translations", "languageIds" to listOf(czechId))
    assertCountsAndDetail(ActivityType.BATCH_CLEAR_TRANSLATIONS, "Translation", KEY_COUNT).forEach {
      it.old("text").assert.isEqualTo("en")
      it.new("text").assert.isNull()
    }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `tag, untag and namespace`() {
    runBatch("tag-keys", "tags" to listOf("new-tag"))
    assertCountsAndDetail(ActivityType.BATCH_TAG_KEYS, "KeyMeta", KEY_COUNT).forEach {
      it.new("tags").assert.isEqualTo(listOf("new-tag"))
    }

    runBatch("untag-keys", "tags" to listOf("new-tag"))
    assertCountsAndDetail(ActivityType.BATCH_UNTAG_KEYS, "KeyMeta", KEY_COUNT).forEach {
      it.old("tags").assert.isEqualTo(listOf("new-tag"))
    }

    runBatch("set-keys-namespace", "namespace" to "new-namespace")
    assertCountsAndDetail(ActivityType.BATCH_SET_KEYS_NAMESPACE, "Key", KEY_COUNT)
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `delete and restore`() {
    runBatch("delete-keys")
    assertCountsAndDetail(ActivityType.KEY_SOFT_DELETE, "Key", KEY_COUNT)
      .map { it.description()["name"] }
      .assert
      .containsExactlyInAnyOrderElementsOf(keys.map { it.name })

    runBatch("restore-keys")
    assertCountsAndDetail(ActivityType.BATCH_KEY_RESTORE, "Key", KEY_COUNT)
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `import of new keys`() {
    importKeys((1..3).map { "imported$it" }, "imported text", "NEW")
    val modified = assertCountsAndDetail(ActivityType.IMPORT, "Key", 3, otherCounts = mapOf("Translation" to 3))
    modified.map { it.new("name") }.assert.containsExactly("imported1", "imported2", "imported3")
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `import to existing keys`() {
    importKeys(keys.map { it.name }, "imported text", "OVERRIDE")
    assertCountsAndDetail(ActivityType.IMPORT, "Translation", KEY_COUNT).forEach {
      it.old("text").assert.isEqualTo("en")
      it.new("text").assert.isEqualTo("imported text")
    }
    latest(ActivityType.IMPORT).counts().assert.doesNotContainKey("Key")
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `import of a key description`() {
    val content = "# first description\nkey1=en\n"
    performProjectAuthMultipart(
      "import",
      listOf(MockMultipartFile("files", "en.properties", "text/plain", content.toByteArray())),
    ).andIsOk
    performProjectAuthPut("import/apply").andIsOk
    val modified = assertCountsAndDetail(ActivityType.IMPORT, "KeyMeta", 1).single()
    modified.new("description").assert.isEqualTo("first description")
    modified.keyName().assert.isEqualTo("key1")
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `create key, edit its name and set translation`() {
    val id =
      performProjectAuthPost("keys", mapOf("name" to "created", "translations" to mapOf("en" to "hello")))
        .andIsCreated
        .andReturn()
        .mapResponseTo<Map<String, Any?>>()["id"]
    latest(ActivityType.CREATE_KEY)
      .inline("Key")
      .new("name")
      .assert
      .isEqualTo("created")
    latest(ActivityType.CREATE_KEY)
      .inline("Translation")
      .new("text")
      .assert
      .isEqualTo("hello")

    performProjectAuthPut("keys/$id", mapOf("name" to "renamed")).andIsOk
    latest(ActivityType.KEY_NAME_EDIT).inline("Key").let {
      it.old("name").assert.isEqualTo("created")
      it.new("name").assert.isEqualTo("renamed")
    }

    setTranslation("renamed", "en", "bye")
    latest(ActivityType.SET_TRANSLATIONS).inline("Translation").let {
      it.old("text").assert.isEqualTo("hello")
      it.new("text").assert.isEqualTo("bye")
    }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `comments`() {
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

  /** @return the modified entities of [entityClass], collected from all pages of the detail */
  private fun assertCountsAndDetail(
    type: ActivityType,
    entityClass: String,
    count: Int,
    otherCounts: Map<String, Int> = mapOf(),
  ): List<Map<String, Any?>> {
    val activity = latest(type)
    activity.counts().assert.containsAllEntriesOf(otherCounts + (entityClass to count))
    val detail = getDetail(activity["revisionId"])
    val detailCounts = detail.groupingBy { it["entityClass"] }.eachCount()
    detailCounts.assert.isEqualTo(activity.counts())
    return detail.filter { it["entityClass"] == entityClass }
  }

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

  private fun Map<String, Any?>.relations() = map("relations")

  private fun Map<String, Any?>.description() = map("description")

  private fun Map<String, Any?>.old(field: String) = map("modifications").map(field)["old"]

  private fun Map<String, Any?>.new(field: String) = map("modifications").map(field)["new"]

  private fun Map<String, Any?>.keyName() = relations().map("key").map("data")["name"]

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
