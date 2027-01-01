package io.tolgee.api.v2.controllers.notification

import io.tolgee.constants.Message
import io.tolgee.development.testDataBuilder.builders.TestDataBuilder
import io.tolgee.development.testDataBuilder.builders.TranslationBuilder
import io.tolgee.development.testDataBuilder.data.CommentMentionsTestData
import io.tolgee.development.testDataBuilder.data.NotificationsTestData
import io.tolgee.development.testDataBuilder.data.WorkNotificationsTestData
import io.tolgee.dtos.request.notification.NotificationsMarkSeenRequest
import io.tolgee.dtos.request.translation.comment.TranslationCommentDto
import io.tolgee.fixtures.andAssertThatJson
import io.tolgee.fixtures.andHasErrorMessage
import io.tolgee.fixtures.andIsNotFound
import io.tolgee.fixtures.andIsOk
import io.tolgee.fixtures.node
import io.tolgee.hateoas.notification.NotificationEnhancer
import io.tolgee.hateoas.notification.NotificationModelAssembler
import io.tolgee.model.enums.ProjectPermissionType
import io.tolgee.model.enums.TranslationCommentState
import io.tolgee.model.notifications.NotificationChannel
import io.tolgee.model.notifications.NotificationType
import io.tolgee.model.notifications.NotificationTypeGroup
import io.tolgee.model.translation.Translation
import io.tolgee.repository.notification.NotificationRepository
import io.tolgee.service.notification.work.KEY_LEVEL_LANGUAGE_ID
import io.tolgee.service.notification.work.WorkNotificationWriter
import io.tolgee.service.notification.work.WorkRun
import io.tolgee.testing.AuthorizedControllerTest
import io.tolgee.util.executeInNewTransaction
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.data.domain.PageImpl
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.web.servlet.ResultActions
import tools.jackson.databind.ObjectMapper
import java.sql.Timestamp
import java.util.Date

class NotificationControllerTest : AuthorizedControllerTest() {
  @Autowired
  lateinit var notificationRepository: NotificationRepository

  @Autowired
  lateinit var jdbcTemplate: JdbcTemplate

  @Autowired
  lateinit var workNotificationWriter: WorkNotificationWriter

  @Autowired
  lateinit var enhancers: List<NotificationEnhancer>

  private var savedRoot: TestDataBuilder? = null

  @AfterEach
  fun cleanup() {
    clearForcedDate()
    savedRoot?.let { testDataService.cleanTestData(it) }
    savedRoot = null
  }

  @Test
  fun `a comment notification carries the comment and links to its thread`() {
    val testData = CommentMentionsTestData()
    with(testData) { tom.setNotification(NotificationTypeGroup.COMMENTS, NotificationChannel.EMAIL, false) }
    save(testData.root)
    val tom = testData.tom.self
    executeInNewTransaction {
      val translation = translationService.get(testData.project.id, testData.greetingEn.self.id)
      translationCommentService.create(
        TranslationCommentDto("@[user:${tom.id}] is this formal enough?", TranslationCommentState.NEEDS_RESOLUTION),
        translation,
        testData.user,
      )
    }
    loginAsUser(tom.username)

    performAuthGet("/v2/notification").andIsOk.andAssertThatJson {
      node("_embedded.notificationModelList[0]") {
        node("type").isEqualTo("COMMENT_MENTION")
        node("originatingUser.name").isEqualTo("Anna Owner")
        node("linkedComment.keyName").isEqualTo("greeting")
        node("linkedComment.languageTag").isEqualTo("en")
        node("linkedComment.mentionedUsers[0].name").isEqualTo("Tom Novak")
        node("link").isEqualTo(
          "/projects/${testData.project.id}/translations/single" +
            "?id=${testData.greeting.self.id}&languages=en&comments=en",
        )
      }
    }
  }

  @Test
  fun `a comment notification hides emails from a recipient who cannot view members`() {
    val testData = CommentMentionsTestData()
    save(testData.root)
    val tom = testData.tom.self
    executeInNewTransaction {
      val translation = translationService.get(testData.project.id, testData.greetingEn.self.id)
      translationCommentService.create(
        TranslationCommentDto("@[user:${tom.id}] is this formal enough?", TranslationCommentState.NEEDS_RESOLUTION),
        translation,
        testData.user,
      )
    }
    loginAsUser(tom.username)

    performAuthGet("/v2/notification").andIsOk.andAssertThatJson {
      node("_embedded.notificationModelList[0]") {
        node("originatingUser.name").isEqualTo("Anna Owner")
        node("originatingUser.username").isEqualTo("")
        node("linkedComment.mentionedUsers[0].name").isEqualTo("Tom Novak")
        node("linkedComment.mentionedUsers[0].username").isEqualTo("")
      }
    }
  }

  @Test
  fun `a comment notification resolves a stored token only for people of the comment's project`() {
    val testData = CommentMentionsTestData()
    lateinit var otherTranslation: TranslationBuilder
    val otherProject =
      testData.root
        .addProject(testData.projectBuilder.self.organizationOwner) { name = "other" }
        .build {
          listOf(testData.tom, testData.zed).forEach { member ->
            addPermission {
              user = member.self
              type = ProjectPermissionType.TRANSLATE
            }
          }
          addLanguage {
            tag = "en"
            name = "English"
          }
          addKey("farewell") { otherTranslation = addTranslation("en", "Bye") }
        }
    save(testData.root)
    val tom = testData.tom.self
    val zed = testData.zed.self
    val mentionBoth =
      TranslationCommentDto("@[user:${tom.id}] @[user:${zed.id}]", TranslationCommentState.NEEDS_RESOLUTION)
    executeInNewTransaction {
      listOf(
        translationService.get(otherProject.self.id, otherTranslation.self.id),
        translationService.get(testData.project.id, testData.greetingEn.self.id),
      ).forEach { translationCommentService.create(mentionBoth, it, testData.user) }
    }
    jdbcTemplate.update(
      "update translation_comment set text = ? where translation_id = ?",
      mentionBoth.text,
      testData.greetingEn.self.id,
    )
    loginAsUser(tom.username)

    performAuthGet("/v2/notification").andIsOk.andAssertThatJson {
      node("_embedded.notificationModelList[0].linkedComment.keyName").isEqualTo("greeting")
      node("_embedded.notificationModelList[0].linkedComment.mentionedUsers").isArray.hasSize(1)
      node("_embedded.notificationModelList[0].linkedComment.mentionedUsers[0].name").isEqualTo("Tom Novak")
      node("_embedded.notificationModelList[1].linkedComment.keyName").isEqualTo("farewell")
      node("_embedded.notificationModelList[1].linkedComment.mentionedUsers").isArray.hasSize(2)
    }
  }

  @Test
  fun `the websocket push, built in the author's request, hides emails from the recipient`() {
    val testData = CommentMentionsTestData()
    save(testData.root)
    val tom = testData.tom.self
    executeInNewTransaction {
      val translation = translationService.get(testData.project.id, testData.greetingEn.self.id)
      translationCommentService.create(
        TranslationCommentDto("@[user:${tom.id}] is this formal enough?", TranslationCommentState.NEEDS_RESOLUTION),
        translation,
        testData.user,
      )
    }
    setSecurityContext(testData.user)

    val model =
      executeInNewTransaction {
        val notification = notificationRepository.findAll().single { it.user.id == tom.id }
        NotificationModelAssembler(enhancers, PageImpl(listOf(notification))).toModel(notification)
      }

    assertThat(model.originatingUser!!.username).isEmpty()
    val mentioned = model.linkedComment!!.mentionedUsers.single()
    assertThat(mentioned.username).isEmpty()
  }

  @Test
  fun `a comment notification hides the comment after the person loses access`() {
    val testData = CommentMentionsTestData(isPublic = false)
    save(testData.root)
    val tom = testData.tom.self
    executeInNewTransaction {
      val translation = translationService.get(testData.project.id, testData.greetingEn.self.id)
      translationCommentService.create(
        TranslationCommentDto("@[user:${tom.id}] is this formal enough?", TranslationCommentState.NEEDS_RESOLUTION),
        translation,
        testData.user,
      )
    }
    permissionService.revoke(tom.id, testData.project.id)
    loginAsUser(tom.username)

    performAuthGet("/v2/notification").andIsOk.andAssertThatJson {
      node("_embedded.notificationModelList[0]") {
        node("type").isEqualTo("COMMENT_MENTION")
        node("linkedComment").isNull()
        node("link").isNull()
      }
    }
  }

  @Test
  fun `gets notifications from newest`() {
    val testData = NotificationsTestData()

    (101L..103).forEach { taskNumber ->
      testData.generateNotificationWithTask(taskNumber)
    }
    testData.generateNotificationWithTask(104).seen = true

    save(testData.root)
    loginAsUser(testData.user.username)

    performAuthGet("/v2/notification?filterSeen=false").andAssertThatJson {
      node("_embedded.notificationModelList").isArray.hasSize(3)
      node("_embedded.notificationModelList[0].linkedTask.name").isEqualTo("Notification task 103")
      node("_embedded.notificationModelList[1].linkedTask.name").isEqualTo("Notification task 102")
      node("_embedded.notificationModelList[2].linkedTask.name").isEqualTo("Notification task 101")
    }

    performAuthGet("/v2/notification").andAssertThatJson {
      node("_embedded.notificationModelList").isArray.hasSize(4)
      node("_embedded.notificationModelList[0].linkedTask.name").isEqualTo("Notification task 104")
      node("_embedded.notificationModelList[0].originatingUser.name").isEqualTo("originating user")
      node("_embedded.notificationModelList[0].originatingUser.username").isEqualTo("notificationsOriginatingUser")
    }
  }

  @Test
  fun `gets notifications by cursor`() {
    val testData = NotificationsTestData()

    (101L..205).forEach { taskNumber ->
      testData.generateNotificationWithTask(taskNumber)
    }

    save(testData.root)
    loginAsUser(testData.user.username)

    var nextCursor: String? = null

    (0..9).forEach { i ->
      getNotificationsByCursor(nextCursor)
        .andAssertThatJson {
          node("_embedded.notificationModelList").isArray.hasSize(10)
          node("_embedded.notificationModelList[0].linkedTask.name").isEqualTo("Notification task ${205 - 10 * i}")
          node("_embedded.notificationModelList[9].linkedTask.name").isEqualTo("Notification task ${205 - 10 * i - 9}")
          node("nextCursor").isNotNull
        }.andDo {
          nextCursor = ObjectMapper().readValue(it.response.contentAsString, Map::class.java)["nextCursor"] as String
        }
    }

    getNotificationsByCursor(nextCursor).andAssertThatJson {
      node("_embedded.notificationModelList").isArray.hasSize(5)
      node("nextCursor").isNull()
    }
  }

  private fun getNotificationsByCursor(cursor: String?): ResultActions {
    val cursorQuery = cursor?.let { "&cursor=$it" } ?: ""
    return performAuthGet("/v2/notification?size=10$cursorQuery")
  }

  @Test
  fun `marks notifications as seen`() {
    val testData = NotificationsTestData()
    val currentUserNotification1 = testData.generateNotificationWithTask(101)
    val currentUserNotification2 = testData.generateNotificationWithTask(102)
    val differentUserNotification = testData.generateNotificationOfAnotherUser(103)

    save(testData.root)
    loginAsUser(testData.user.username)

    performAuthPut(
      "/v2/notifications-mark-seen",
      NotificationsMarkSeenRequest().apply {
        notificationIds =
          listOf(
            currentUserNotification1.id,
            currentUserNotification2.id,
            differentUserNotification.id,
          )
      },
    ).andIsOk

    val notifications = notificationRepository.findAll()

    assertThat(notifications.find { it.id == currentUserNotification1.id }?.seen).isTrue()
    assertThat(notifications.find { it.id == currentUserNotification2.id }?.seen).isTrue()
    assertThat(notifications.find { it.id == differentUserNotification.id }?.seen).isFalse()
  }

  @Test
  fun `a grown notification comes first`() {
    val testData = NotificationsTestData()
    (101L..103).forEach { testData.generateNotificationWithTask(it) }
    setForcedDate(Date(1_800_000_000_000))
    save(testData.root)
    loginAsUser(testData.user.username)

    setForcedDate(Date(1_700_000_000_000))
    writeWork(testData.user.id, testData.project.id)
    performAuthGet("/v2/notification").andAssertThatJson {
      node("_embedded.notificationModelList[3].type").isEqualTo("TRANSLATIONS_TO_CHECK")
    }

    setForcedDate(Date(1_900_000_000_000))
    writeWork(testData.user.id, testData.project.id)
    performAuthGet("/v2/notification").andAssertThatJson {
      node("_embedded.notificationModelList[0].type").isEqualTo("TRANSLATIONS_TO_CHECK")
      node("_embedded.notificationModelList[0].number").isEqualTo(2)
      node("_embedded.notificationModelList[0].reasonCounts.OUTDATED").isEqualTo(2)
      node("_embedded.notificationModelList[0].updatedAt").isEqualTo(1_900_000_000_000)
    }
  }

  @Test
  fun `cursor pages by last change with no missing or repeated rows`() {
    val testData = NotificationsTestData()
    (1L..25).forEach { testData.generateNotificationWithTask(it) }
    save(testData.root)
    loginAsUser(testData.user.username)
    jdbcTemplate.update(
      "update notification set updated_at = timestamp '2026-01-01' + ((id * 7) % 5) * interval '1 minute' " +
        "where user_id = ?",
      testData.user.id,
    )
    val expected =
      jdbcTemplate.queryForList(
        "select id from notification where user_id = ? order by updated_at desc, id desc",
        Long::class.java,
        testData.user.id,
      )

    val ids = mutableListOf<Long>()
    var cursor: String? = null
    do {
      getNotificationsByCursor(cursor).andDo {
        val body = ObjectMapper().readValue(it.response.contentAsString, Map::class.java)
        val list = ((body["_embedded"] as Map<*, *>)["notificationModelList"] as List<*>)
        ids.addAll(list.map { item -> ((item as Map<*, *>)["id"] as Number).toLong() })
        cursor = body["nextCursor"] as String?
      }
    } while (cursor != null)

    assertThat(ids).containsExactlyElementsOf(expected)
  }

  @Test
  fun `a notification of a soft-deleted project is not in the list`() {
    val testData = WorkNotificationsTestData()
    testData.addWorkNotification(testData.jana, NotificationType.TRANSLATIONS_TO_CHECK, Date())
    save(testData.root)
    executeInNewTransaction { projectService.softDeleteAllInOrganization(testData.project.organizationOwner.id) }
    loginAsUser(testData.jana.self.username)

    performAuthGet("/v2/notification").andIsOk.andAssertThatJson {
      node("_embedded").isAbsent()
    }
  }

  @Test
  fun `a notification of a soft-deleted project is not found`() {
    val testData = WorkNotificationsTestData()
    val notification = testData.addWorkNotification(testData.jana, NotificationType.TRANSLATIONS_TO_CHECK, Date())
    save(testData.root)
    executeInNewTransaction { projectService.softDeleteAllInOrganization(testData.project.organizationOwner.id) }
    loginAsUser(testData.jana.self.username)

    performAuthGet("/v2/notification/${notification.id}")
      .andIsNotFound
      .andHasErrorMessage(Message.RESOURCE_NOT_FOUND)
  }

  @Test
  fun `gets one notification and not another user's`() {
    val testData = NotificationsTestData()
    val own = testData.generateNotificationWithTask(101)
    val other = testData.generateNotificationOfAnotherUser(102)
    save(testData.root)
    loginAsUser(testData.user.username)

    performAuthGet("/v2/notification/${own.id}").andAssertThatJson {
      node("id").isEqualTo(own.id)
      node("linkedTask.name").isEqualTo("Notification task 101")
    }
    performAuthGet("/v2/notification/${other.id}").andIsNotFound
  }

  @Test
  fun `project settings of a translator list only their languages`() {
    val testData = WorkNotificationsTestData()
    save(testData.root)
    loginAsUser(testData.jana.self.username)

    performAuthGet("/v2/notification-settings/projects").andIsOk.andAssertThatJson {
      node("[0].availableLanguages").isArray.hasSize(1)
      node("[0].availableLanguages[0].tag").isEqualTo("de")
    }
  }

  @Test
  fun `project settings list only the kinds of work the person's permission allows`() {
    val testData = WorkNotificationsTestData()
    save(testData.root)

    loginAsUser(testData.viewer.self.username)
    performAuthGet("/v2/notification-settings/projects").andIsOk.andAssertThatJson {
      node("[0].availableGroups").isArray.containsExactlyInAnyOrder("TASKS", "ACCOUNT_SECURITY", "MENTIONS")
    }
    loginAsUser(testData.jana.self.username)
    performAuthGet("/v2/notification-settings/projects").andIsOk.andAssertThatJson {
      node("[0].availableGroups").isArray.containsExactlyInAnyOrder(
        "TASKS",
        "ACCOUNT_SECURITY",
        "MENTIONS",
        "NEW_KEYS",
        "TRANSLATIONS_TO_CHECK",
        "COMMENTS",
      )
    }
    loginAsUser(testData.tom.self.username)
    performAuthGet("/v2/notification-settings/projects").andIsOk.andAssertThatJson {
      node("[0].availableGroups").isArray.contains("SUGGESTIONS")
    }
  }

  @Test
  fun `project settings of a reviewer list their review-only languages`() {
    val testData = WorkNotificationsTestData()
    val rita = testData.addReviewOnlyMember()
    save(testData.root)
    loginAsUser(rita.self.username)

    performAuthGet("/v2/notification-settings/projects").andIsOk.andAssertThatJson {
      node("[0].availableLanguages").isArray.hasSize(1)
      node("[0].availableLanguages[0].tag").isEqualTo("de")
    }
  }

  @Test
  fun `work notification link opens its own keys in the base and the person's languages`() {
    val testData = WorkNotificationsTestData()
    val toCheck = testData.addWorkNotification(testData.jana, NotificationType.TRANSLATIONS_TO_CHECK, Date())
    save(testData.root)
    loginAsUser(testData.jana.self.username)

    performAuthGet("/v2/notification").andAssertThatJson {
      node("_embedded.notificationModelList[0].link").isEqualTo(
        "/projects/${testData.project.id}/translations?languages=en&languages=de&notification=${toCheck.id}",
      )
    }
  }

  @Test
  fun `a work notification lists the languages of its counted items`() {
    val testData = WorkNotificationsTestData()
    val started = Date(1_800_000_000_000)
    val newKeys = testData.addWorkNotification(testData.eva, NotificationType.NEW_KEYS, started)
    val toCheck = testData.addWorkNotification(testData.eva, NotificationType.TRANSLATIONS_TO_CHECK, started)
    save(testData.root)
    val counted = Timestamp(started.time + 60_000)
    addItem(testData, "TRANSLATIONS_TO_CHECK", testData.cartTotalFr.self, "REVIEW", counted)
    addItem(testData, "TRANSLATIONS_TO_CHECK", testData.cartTotalDe.self, "EDIT", counted)
    addItem(testData, "TRANSLATIONS_TO_CHECK", testData.cartEmptyDe.self, "EDIT", counted)
    addNewKeyItem(testData, testData.cartPay.self.id, counted)
    loginAsUser(testData.eva.self.username)

    performAuthGet("/v2/notification/${toCheck.id}").andIsOk.andAssertThatJson {
      node("languages").isArray.hasSize(2)
      node("languages[0].tag").isEqualTo("de")
      node("languages[0].name").isEqualTo("German")
      node("languages[1].tag").isEqualTo("fr")
    }
    performAuthGet("/v2/notification/${newKeys.id}").andIsOk.andAssertThatJson {
      node("languages").isArray.isEmpty()
    }
  }

  @Test
  fun `work notification link opens the base language and the languages of its flags`() {
    val testData = WorkNotificationsTestData()
    val started = Date(1_800_000_000_000)
    val newKeys = testData.addWorkNotification(testData.eva, NotificationType.NEW_KEYS, started)
    val toCheck = testData.addWorkNotification(testData.eva, NotificationType.TRANSLATIONS_TO_CHECK, started)
    save(testData.root)
    val counted = Timestamp(started.time + 60_000)
    addItem(testData, "TRANSLATIONS_TO_CHECK", testData.cartTotalDe.self, "EDIT", counted)
    addNewKeyItem(testData, testData.cartPay.self.id, counted)
    loginAsUser(testData.eva.self.username)
    val translations = "/projects/${testData.project.id}/translations"

    performAuthGet("/v2/notification/${toCheck.id}").andIsOk.andAssertThatJson {
      node("link").isEqualTo("$translations?languages=en&languages=de&notification=${toCheck.id}")
    }
    performAuthGet("/v2/notification/${newKeys.id}").andIsOk.andAssertThatJson {
      node("link").isEqualTo("$translations?languages=en&languages=de&languages=fr&notification=${newKeys.id}")
    }
  }

  private fun addItem(
    testData: WorkNotificationsTestData,
    type: String,
    translation: Translation,
    audience: String,
    lastAddedAt: Timestamp,
  ) = insertItem(testData, type, translation.id, translation.language.id, audience, lastAddedAt)

  private fun addNewKeyItem(
    testData: WorkNotificationsTestData,
    keyId: Long,
    lastAddedAt: Timestamp,
  ) = insertItem(testData, "NEW_KEYS", keyId, KEY_LEVEL_LANGUAGE_ID, "EDIT", lastAddedAt)

  private fun insertItem(
    testData: WorkNotificationsTestData,
    type: String,
    itemId: Long,
    languageId: Long,
    audience: String,
    lastAddedAt: Timestamp,
  ) {
    jdbcTemplate.update(
      "insert into notification_item (project_id, type, item_id, language_id, audience, last_added_at) " +
        "values (?, ?, ?, ?, ?, ?)",
      testData.project.id,
      type,
      itemId,
      languageId,
      audience,
      lastAddedAt,
    )
  }

  private fun save(root: TestDataBuilder) {
    testDataService.saveTestData(root)
    savedRoot = root
  }

  private fun writeWork(
    userId: Long,
    projectId: Long,
  ) {
    val run = WorkRun(projectId, Date(currentDateProvider.date.time))
    run.bellStartedAt = mutableMapOf()
    run.addBell(userId, NotificationType.TRANSLATIONS_TO_CHECK, "OUTDATED")
    executeInNewTransaction { workNotificationWriter.write(run) }
  }
}
