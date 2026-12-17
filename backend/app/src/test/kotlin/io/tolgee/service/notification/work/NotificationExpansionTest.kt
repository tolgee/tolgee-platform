package io.tolgee.service.notification.work

import io.tolgee.ProjectAuthControllerTest
import io.tolgee.development.testDataBuilder.data.WorkNotificationsTestData
import io.tolgee.dtos.request.translation.SetTranslationsWithKeyDto
import io.tolgee.fixtures.AuthorizedRequestFactory
import io.tolgee.fixtures.andIsCreated
import io.tolgee.fixtures.andIsOk
import io.tolgee.repository.notification.NotificationPendingRepository
import io.tolgee.testing.annotations.ProjectJWTAuthTestMethod
import io.tolgee.testing.assert
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.mock.web.MockMultipartFile
import org.springframework.mock.web.MockPart
import org.springframework.test.web.servlet.ResultActions
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders
import tools.jackson.module.kotlin.jacksonObjectMapper

class NotificationExpansionTest : ProjectAuthControllerTest("/v2/projects/") {
  private lateinit var testData: WorkNotificationsTestData

  @Autowired
  lateinit var jdbcTemplate: JdbcTemplate

  @Autowired
  lateinit var expander: NotificationRevisionExpander

  @Autowired
  lateinit var notificationPendingRepository: NotificationPendingRepository

  private val notificationsProperties get() = tolgeeProperties.notifications

  private var originalPageSize = 0
  private var originalBudget = 0L

  @BeforeEach
  fun setup() {
    originalPageSize = notificationsProperties.pageSize
    originalBudget = notificationsProperties.runBudgetInMs
    testData = WorkNotificationsTestData()
    testDataService.saveTestData(testData.root)
    userAccount = testData.anna
    projectSupplier = { testData.project }
  }

  @AfterEach
  fun cleanup() {
    notificationsProperties.pageSize = originalPageSize
    notificationsProperties.runBudgetInMs = originalBudget
    testDataService.cleanTestData(testData.root)
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `a created key is a new-key item without a language`() {
    createKeyWithTranslations("new.key", mapOf("en" to "New"))
    processPending()

    val keyId = keyService.get(testData.project.id, "new.key", null).id
    items().assert.contains(newKeyItem(keyId))
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `a restored key is a new-key item again`() {
    val keyId = testData.cartEmpty.self.id
    performProjectAuthDelete("keys/$keyId").andIsOk
    performProjectAuthPut("keys/trash/$keyId/restore").andIsOk
    processPending()

    items().assert.containsExactly(newKeyItem(keyId))
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `an added comment is an item in the language of its translation`() {
    val translationId = translationId("de")
    val commentId = addComment(translationId)
    processPending()

    val german =
      testData.projectBuilder
        .getLanguageByTag("de")!!
        .self.id
    items().assert.containsExactly(
      Item(
        type = "COMMENT_ADDED",
        itemId = commentId,
        keyId = testData.cartTotal.self.id,
        languageId = german,
        cleared = false,
        authorId = testData.anna.id,
      ),
    )
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `a comment in another branch is an item too`() {
    testDataService.cleanTestData(testData.root)
    testData = WorkNotificationsTestData().apply { addBranches() }
    testDataService.saveTestData(testData.root)
    userAccount = testData.anna
    projectSupplier = { testData.project }
    val featureTranslationId =
      jdbcTemplate.queryForObject(
        "select t.id from translation t join key k on k.id = t.key_id where k.name = 'feature.key'",
        Long::class.java,
      )!!

    val commentId = addComment(featureTranslationId)
    processPending()

    items().map { it.type to it.itemId }.assert.containsExactly("COMMENT_ADDED" to commentId)
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `translation text changed`() {
    setText("de", "Gesamt")
    processPending()

    items().assert.containsExactly(translationItem("de", cleared = false))
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `a changed translation state makes the translation an item`() {
    val translationId = translationId("de")
    performProjectAuthPut("translations/$translationId/set-state/REVIEWED").andIsOk
    processPending()

    items().assert.containsExactly(translationItem("de", cleared = false))
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `a base text change makes the outdated translations items`() {
    setText("en", "Sum")
    processPending()

    items().assert.contains(translationItem("de", cleared = false), translationItem("fr", cleared = false))
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `an imported base text change makes the other translations items`() {
    importJson("en.json", mapOf("cart.total" to "Sum"), mapOf("forceMode" to "OVERRIDE")).andIsOk
    processPending()

    items().assert.contains(translationItem("de", cleared = false), translationItem("fr", cleared = false))
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `a cleared translation is an item marked as cleared`() {
    setText("de", "")
    processPending()

    items().assert.containsExactly(translationItem("de", cleared = true))
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `a deleted translation creates no item`() {
    val keyId = testData.cartEmpty.self.id
    performProjectAuthDelete("keys/$keyId").andIsOk
    performProjectAuthDelete("keys/trash/$keyId").andIsOk
    deletedTranslationRows().assert.isGreaterThan(0)
    processPending()

    items().assert.isEmpty()
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `small revisions are expanded together, each item with its own revision's author`() {
    createKeyWithTranslations("anna.key", mapOf("en" to "Anna"))
    userAccount = testData.tom.self
    setText("de", "Von Tom")
    pendingRevisionCount().assert.isEqualTo(2)

    processPendingTogether()

    val annaKeyId = keyService.get(testData.project.id, "anna.key", null).id
    items().assert.contains(newKeyItem(annaKeyId))
    items().assert.contains(translationItem("de", cleared = false).copy(authorId = testData.tom.self.id))
    pendingRevisionCount().assert.isEqualTo(0)
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `revisions expanded together continue from a cursor when a page is full`() {
    notificationsProperties.pageSize = 2
    notificationsProperties.runBudgetInMs = 0
    setText("de", "Erst")
    createKeyWithTranslations("big.key", mapOf("en" to "Big", "de" to "Groß", "fr" to "Grand"))

    processPendingTogether()
    pendingRevisionCount().assert.isEqualTo(1)
    cursorEntityIds().single().assert.isNotNull()

    repeat(5) { processPending() }
    items().assert.hasSize(5)
    items().toSet().assert.hasSize(5)
    pendingRevisionCount().assert.isEqualTo(0)
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `a revision bigger than a page is expanded in full`() {
    notificationsProperties.pageSize = 2
    createKeyWithTranslations("big.key", mapOf("en" to "Big", "de" to "Groß", "fr" to "Grand"))
    processPending()

    items().map { it.type }.assert.containsExactlyInAnyOrder(
      "NEW_KEYS",
      "TRANSLATIONS_TO_CHECK",
      "TRANSLATIONS_TO_CHECK",
      "TRANSLATIONS_TO_CHECK",
    )
    pendingRevisionCount().assert.isEqualTo(0)
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `a budget stop continues from the cursor`() {
    notificationsProperties.pageSize = 2
    notificationsProperties.runBudgetInMs = 0
    createKeyWithTranslations("big.key", mapOf("en" to "Big", "de" to "Groß", "fr" to "Grand"))

    processPending()
    items().size.assert.isBetween(1, 3)
    cursorEntityIds().single().assert.isNotNull()

    repeat(5) { processPending() }
    items().assert.hasSize(4)
    items().toSet().assert.hasSize(4)
    pendingRevisionCount().assert.isEqualTo(0)
  }

  data class Item(
    val type: String,
    val itemId: Long,
    val keyId: Long,
    val languageId: Long,
    val cleared: Boolean,
    val authorId: Long?,
  )

  private fun translationItem(
    languageTag: String,
    cleared: Boolean,
  ): Item {
    val language = testData.projectBuilder.getLanguageByTag(languageTag)!!.self
    return Item(
      type = "TRANSLATIONS_TO_CHECK",
      itemId = translationId(languageTag),
      keyId = testData.cartTotal.self.id,
      languageId = language.id,
      cleared = cleared,
      authorId = testData.anna.id,
    )
  }

  private fun newKeyItem(keyId: Long) =
    Item(
      type = "NEW_KEYS",
      itemId = keyId,
      keyId = keyId,
      languageId = KEY_LEVEL_LANGUAGE_ID,
      cleared = false,
      authorId = testData.anna.id,
    )

  private fun translationId(languageTag: String): Long =
    jdbcTemplate.queryForObject(
      "select t.id from translation t join language l on l.id = t.language_id where t.key_id = ? and l.tag = ?",
      Long::class.java,
      testData.cartTotal.self.id,
      languageTag,
    )!!

  private fun createKeyWithTranslations(
    name: String,
    translations: Map<String, String>,
  ) {
    performProjectAuthPost("keys", mapOf("name" to name, "translations" to translations)).andIsCreated
  }

  private fun setText(
    languageTag: String,
    text: String,
  ) {
    performProjectAuthPut(
      "translations",
      SetTranslationsWithKeyDto(key = "cart.total", translations = mapOf(languageTag to text)),
    ).andIsOk
  }

  private fun importJson(
    fileName: String,
    content: Map<String, Any?>,
    params: Map<String, Any?>,
  ): ResultActions {
    val mapper = jacksonObjectMapper()
    val builder = MockMvcRequestBuilders.multipart("/v2/projects/${testData.project.id}/single-step-import")
    builder.file(MockMultipartFile("files", fileName, "application/json", mapper.writeValueAsBytes(content)))
    builder.part(MockPart("params", mapper.writeValueAsBytes(params)))
    return mvc.perform(AuthorizedRequestFactory.addToken(builder))
  }

  private fun addComment(translationId: Long): Long =
    performProjectAuthPost(
      "translations/$translationId/comments",
      mapOf("text" to "Is this formal enough?", "state" to "NEEDS_RESOLUTION"),
    ).andIsCreated.andReturn().response.contentAsString.let {
      jacksonObjectMapper().readTree(it).get("id").asLong()
    }

  private fun processPendingTogether() {
    executeInNewTransaction {
      expander.expandRevisionsWithinBudget(
        notificationPendingRepository.findPendingRevisions(testData.project.id, 100),
        NotificationWorkBudget(System.nanoTime(), notificationsProperties.runBudgetInMs),
      )
    }
  }

  private fun processPending() {
    executeInNewTransaction {
      notificationPendingRepository
        .findPendingRevisions(testData.project.id, 100)
        .forEach {
          expander.expandRevisionWithinBudget(
            it,
            NotificationWorkBudget(System.nanoTime(), notificationsProperties.runBudgetInMs),
          )
        }
    }
  }

  private fun items(): List<Item> =
    jdbcTemplate.query(
      """
      select type, item_id, key_id, language_id, cleared, author_id
      from notification_pending_item where project_id = ? order by id
      """,
      { rs, _ ->
        Item(
          rs.getString("type"),
          rs.getLong("item_id"),
          rs.getLong("key_id"),
          rs.getLong("language_id"),
          rs.getBoolean("cleared"),
          rs.getObject("author_id") as Long?,
        )
      },
      testData.project.id,
    )

  private fun pendingRevisionCount(): Int =
    jdbcTemplate.queryForObject(
      "select count(*) from notification_pending_revision where project_id = ?",
      Int::class.java,
      testData.project.id,
    )!!

  private fun cursorEntityIds(): List<Long?> =
    jdbcTemplate.queryForList(
      "select cursor_entity_id from notification_pending_revision where project_id = ?",
      Long::class.java,
      testData.project.id,
    )

  private fun deletedTranslationRows(): Int =
    jdbcTemplate.queryForObject(
      """
      select count(*) from activity_modified_entity me
      join activity_revision ar on ar.id = me.activity_revision_id
      where ar.project_id = ? and me.entity_class = 'Translation' and me.revision_type = 2
      """,
      Int::class.java,
      testData.project.id,
    )!!
}
