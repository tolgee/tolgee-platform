package io.tolgee.api.v2.controllers

import io.tolgee.ProjectAuthControllerTest
import io.tolgee.activity.stream.ActivityStreamService
import io.tolgee.development.testDataBuilder.data.CommentMentionsTestData
import io.tolgee.dtos.request.translation.comment.TranslationCommentWithLangKeyDto
import io.tolgee.fixtures.andAssertThatJson
import io.tolgee.fixtures.andIsBadRequest
import io.tolgee.fixtures.andIsCreated
import io.tolgee.fixtures.andIsOk
import io.tolgee.fixtures.mapResponseTo
import io.tolgee.fixtures.waitForNotThrowing
import io.tolgee.model.enums.TranslationCommentState
import io.tolgee.repository.translation.TranslationCommentRepository
import io.tolgee.testing.annotations.ProjectJWTAuthTestMethod
import io.tolgee.testing.assertions.Assertions.assertThat
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import tools.jackson.databind.JsonNode

class ProjectActivityStreamTest : ProjectAuthControllerTest("/v2/projects/") {
  @Autowired
  private lateinit var translationCommentRepository: TranslationCommentRepository

  private var cleanup: () -> Unit = {}

  @AfterEach
  fun cleanTestData() {
    cleanup()
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `filters by type and mention`() {
    val testData = saveCommentData()
    comment(testData, "plain")
    comment(testData, "@[user:${testData.tom.self.id}] hi")
    setTranslation(testData.greeting.self.name, "en", "Hi")

    assertStream("", "SET_TRANSLATIONS", "TRANSLATION_COMMENT_ADD", "TRANSLATION_COMMENT_ADD")
    assertStream("filterType=TRANSLATION_COMMENT_ADD", "TRANSLATION_COMMENT_ADD", "TRANSLATION_COMMENT_ADD")
    assertStream("filterMentions=true", "TRANSLATION_COMMENT_ADD")
    assertStream("filterMentions=true&filterType=SET_TRANSLATIONS", "SET_TRANSLATIONS", "TRANSLATION_COMMENT_ADD")
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `rejects an unknown type`() {
    saveCommentData()
    performProjectAuthGet("activity/stream?filterType=NONSENSE").andIsBadRequest
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `filters by language including comments and changes of the language itself`() {
    val testData = saveGermanData()
    comment(testData, "English comment")
    setTranslation(testData.greeting.self.name, "de", "Hallo")
    val german = testData.projectBuilder.getLanguageByTag("de")!!.self
    performProjectAuthPut(
      "languages/${german.id}",
      mapOf("name" to "Deutsch", "originalName" to "Deutsch", "tag" to "de", "flagEmoji" to "x"),
    ).andIsOk

    assertStream("filterLanguage=${testData.englishLanguage.id}", "TRANSLATION_COMMENT_ADD")
    assertStream("filterLanguage=${german.id}", "EDIT_LANGUAGE", "SET_TRANSLATIONS")
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `excluding a language keeps activity without a language and of other languages`() {
    val testData = saveGermanData()
    val german = testData.projectBuilder.getLanguageByTag("de")!!.self
    comment(testData, "English comment")
    setTranslation(testData.greeting.self.name, "de", "Only German")
    performProjectAuthPost("keys", mapOf("name" to "without language")).andIsCreated
    performProjectAuthPost(
      "translations",
      mapOf("key" to testData.greeting.self.name, "translations" to mapOf("en" to "Both", "de" to "Beide")),
    ).andIsOk

    assertStream(
      "filterNotLanguage=${german.id}",
      "SET_TRANSLATIONS",
      "CREATE_KEY",
      "TRANSLATION_COMMENT_ADD",
    )
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `filters by author and keeps activity without an author when excluding one`() {
    val testData = saveCommentData()
    comment(testData, "By Anna")
    userAccount = testData.tom.self
    setTranslation(testData.greeting.self.name, "en", "By Tom")
    userAccount = testData.user
    performProjectAuthPost("keys", mapOf("name" to "by nobody")).andIsCreated
    updateRevisions(testData, "CREATE_KEY", "ar.authorId = null")

    val anna = testData.user.id
    assertStream("filterAuthor=$anna", "TRANSLATION_COMMENT_ADD")
    assertStream("filterNotAuthor=$anna", "CREATE_KEY", "SET_TRANSLATIONS")
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `filters by time`() {
    val testData = saveCommentData()
    comment(testData, "now")

    val now = currentDateProvider.date.time
    assertStream("filterFrom=${now - HOUR}&filterTo=${now + HOUR}", "TRANSLATION_COMMENT_ADD")
    assertStream("filterTo=${now - HOUR}")
    assertStream("filterFrom=${now + HOUR}")
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `orders by time, not by id`() {
    val testData = saveCommentData()
    comment(testData, "lower id")
    setTranslation(testData.greeting.self.name, "en", "higher id")
    updateRevisions(testData, "SET_TRANSLATIONS", "ar.timestamp = {ts '2020-01-01 00:00:00'}")

    assertStream("", "TRANSLATION_COMMENT_ADD", "SET_TRANSLATIONS")
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `lists only the project it is asked for`() {
    val testData = CommentMentionsTestData()
    val otherProject = testData.addOtherProject()
    save(testData)
    comment(testData, "in the first project")
    projectSupplier = { otherProject.self }
    performProjectAuthPost("keys", mapOf("name" to "in the other project")).andIsCreated
    assertStream("", "CREATE_KEY")

    projectSupplier = { testData.project }
    assertStream("", "TRANSLATION_COMMENT_ADD")
    performProjectAuthGet("activity/stream/bounds").andIsOk.andAssertThatJson {
      node("presentTypes").isArray.contains("TRANSLATION_COMMENT_ADD").doesNotContain("CREATE_KEY")
    }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `lists a batch operation once, without its chunks`() {
    val testData = saveCommentData()
    setTranslation(testData.greeting.self.name, "en", "Hi")
    performProjectAuthPost(
      "start-batch-job/set-translation-state",
      mapOf(
        "keyIds" to listOf(testData.greeting.self.id),
        "languageIds" to listOf(testData.englishLanguage.id),
        "state" to "REVIEWED",
      ),
    ).andIsOk

    waitForNotThrowing(timeout = 20_000, pollTime = 200) {
      assertStream("", "BATCH_SET_TRANSLATION_STATE", "SET_TRANSLATIONS")
    }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `only counts the entities of a large bulk revision`() {
    val testData = saveCommentData()
    val ids =
      (0..ActivityStreamService.MAX_LISTED_ENTITIES_OF_CLASS).map {
        setTranslation("key $it", "en", "text")
        keyService.get(testData.project.id, "key $it", null).id
      }
    performProjectAuthDelete("keys/${ids.joinToString(",")}").andIsOk

    performProjectAuthGet("activity/stream?filterType=KEY_SOFT_DELETE").andIsOk.andAssertThatJson {
      node("_embedded.activities[0].counts.Key").isEqualTo(ids.size)
      node("_embedded.activities[0].modifiedEntities.Key").isAbsent()
    }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `pages from the newest`() {
    val testData = saveCommentData()
    comment(testData, "first")
    setTranslation(testData.greeting.self.name, "en", "second")

    assertStream("size=1&page=0", "SET_TRANSLATIONS", total = 2)
    assertStream("size=1&page=1", "TRANSLATION_COMMENT_ADD", total = 2)
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `lists changed entities of every small bulk revision`() {
    val testData = saveCommentData()
    val second = "second key"
    setTranslation(second, "en", "Second")
    val secondId = keyService.get(testData.project.id, second, null).id
    performProjectAuthDelete("keys/${testData.greeting.self.id}").andIsOk
    performProjectAuthDelete("keys/$secondId").andIsOk

    performProjectAuthGet("activity/stream?filterType=KEY_SOFT_DELETE").andIsOk.andAssertThatJson {
      node("_embedded.activities").isArray.hasSize(2)
      node("_embedded.activities[0].modifiedEntities.Key[0].entityId").isEqualTo(secondId)
      node("_embedded.activities[1].modifiedEntities.Key[0].entityId").isEqualTo(testData.greeting.self.id)
    }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `names the key of a resolved comment`() {
    val testData = saveCommentData()
    comment(testData, "resolve me")
    val comment = translationCommentRepository.findAll().single { it.text == "resolve me" }
    performProjectAuthPut(
      "translations/${comment.translation.id}/comments/${comment.id}/set-state/RESOLVED",
      null,
    ).andIsOk

    performProjectAuthGet("activity/stream?filterType=TRANSLATION_COMMENT_SET_STATE").andIsOk.andAssertThatJson {
      val relations = "_embedded.activities[0].modifiedEntities.TranslationComment[0].relations.translation.relations"
      node("$relations.key.data.name").isEqualTo(testData.greeting.self.name)
      node("$relations.language.data.tag").isEqualTo("en")
    }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `community viewer gets only contributions even when asking for more`() {
    val testData = saveCommentData()
    comment(testData, "visible")
    performProjectAuthPost("keys", mapOf("name" to "hidden")).andIsCreated

    assertStream("filterType=CREATE_KEY", "CREATE_KEY")
    userAccount = testData.zed.self
    assertStream("filterType=CREATE_KEY")
    assertStream("", "TRANSLATION_COMMENT_ADD")
    performProjectAuthGet("activity/stream/bounds").andIsOk.andAssertThatJson {
      node("presentTypes").isArray.containsExactlyInAnyOrder("SET_TRANSLATIONS", "TRANSLATION_COMMENT_ADD")
      node("since").isNumber
    }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `hides bulk activity without any change like the project activity`() {
    val testData = saveCommentData()
    comment(testData, "a real change")
    performProjectAuthPost("keys", mapOf("name" to "nothing imported")).andIsCreated
    setTranslation(testData.greeting.self.name, "en", "nothing merged")
    removeChanges(testData, "CREATE_KEY")
    removeChanges(testData, "SET_TRANSLATIONS")
    updateRevisions(testData, "CREATE_KEY", "ar.type = IMPORT")
    updateRevisions(testData, "SET_TRANSLATIONS", "ar.type = BRANCH_MERGE")

    assertStream("", "BRANCH_MERGE", "TRANSLATION_COMMENT_ADD")
    assertSameAsProjectActivity("")
  }

  private fun assertSameAsProjectActivity(query: String) {
    val (stream, activity) =
      listOf("activity/stream?$query", "activity?sort=timestamp,desc&$query").map { url ->
        performProjectAuthGet(url)
          .andIsOk
          .andReturn()
          .mapResponseTo<JsonNode>()
          .at("/_embedded/activities")
          .values()
          .map { it["revisionId"].asLong() }
      }
    assertThat(stream).isEqualTo(activity).isNotEmpty
  }

  private fun updateRevisions(
    testData: CommentMentionsTestData,
    type: String,
    set: String,
  ) = executeInNewTransaction {
    entityManager
      .createQuery("update ActivityRevision ar set $set where ar.projectId = :projectId and ar.type = $type")
      .setParameter("projectId", testData.project.id)
      .executeUpdate()
  }

  private fun removeChanges(
    testData: CommentMentionsTestData,
    type: String,
  ) = executeInNewTransaction {
    entityManager
      .createNativeQuery(
        """
        update activity_modified_entity set modifications = '{}', revision_type = 1
        where activity_revision_id in (select id from activity_revision where project_id = :projectId and type = :type)
        """,
      ).setParameter("projectId", testData.project.id)
      .setParameter("type", type)
      .executeUpdate()
  }

  private fun saveGermanData() =
    CommentMentionsTestData().also {
      it.addGermanTranslator()
      save(it)
    }

  private fun saveCommentData() = CommentMentionsTestData().also(::save)

  private fun save(testData: CommentMentionsTestData) {
    testDataService.saveTestData(testData.root)
    cleanup = { testDataService.cleanTestData(testData.root) }
    projectSupplier = { testData.project }
    userAccount = testData.user
  }

  private fun comment(
    testData: CommentMentionsTestData,
    text: String,
  ) {
    performProjectAuthPost(
      "translations/create-comment",
      TranslationCommentWithLangKeyDto(
        keyId = testData.greeting.self.id,
        languageId = testData.englishLanguage.id,
        text = text,
        state = TranslationCommentState.NEEDS_RESOLUTION,
      ),
    ).andIsCreated
  }

  private fun setTranslation(
    key: String,
    language: String,
    text: String,
  ) {
    performProjectAuthPost("translations", mapOf("key" to key, "translations" to mapOf(language to text))).andIsOk
  }

  private fun assertStream(
    query: String,
    vararg types: String,
    total: Int = types.size,
  ) {
    performProjectAuthGet("activity/stream?$query").andIsOk.andAssertThatJson {
      node("page.totalElements").isEqualTo(total)
      if (types.isEmpty()) return@andAssertThatJson
      node("_embedded.activities").isArray.hasSize(types.size)
      types.forEachIndexed { index, type -> node("_embedded.activities[$index].type").isEqualTo(type) }
    }
  }

  companion object {
    private const val HOUR = 3_600_000L
  }
}
