package io.tolgee.api.v2.controllers

import ch.qos.logback.classic.Level
import ch.qos.logback.classic.Logger
import ch.qos.logback.classic.spi.ILoggingEvent
import ch.qos.logback.core.read.ListAppender
import com.posthog.server.PostHog
import io.tolgee.component.reporting.BusinessEventPublisher
import io.tolgee.component.reporting.OnBusinessEventToCaptureEvent
import io.tolgee.development.testDataBuilder.data.PublicProjectsControllerTestData
import io.tolgee.fixtures.EmailTestUtil
import io.tolgee.fixtures.andIsOk
import io.tolgee.fixtures.assertPostHogEventReported
import io.tolgee.model.UserAccount
import io.tolgee.testing.AuthorizedControllerTest
import io.tolgee.testing.assert
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.Mockito
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.test.context.TestExecutionListeners
import org.springframework.test.context.event.ApplicationEventsHolder
import org.springframework.test.context.event.ApplicationEventsTestExecutionListener
import org.springframework.test.context.event.RecordApplicationEvents

@RecordApplicationEvents
@TestExecutionListeners(listeners = [ApplicationEventsTestExecutionListener::class])
class BusinessEventControllerTest : AuthorizedControllerTest() {
  private lateinit var testData: PublicProjectsControllerTestData

  @Autowired
  lateinit var postHog: PostHog

  @Autowired
  private lateinit var emailTestUtil: EmailTestUtil

  @Autowired
  private lateinit var businessEventPublisher: BusinessEventPublisher

  @BeforeEach
  fun setup() {
    testData = PublicProjectsControllerTestData()
    testDataService.saveTestData(testData.root)
  }

  @AfterEach
  fun clean() {
    testDataService.cleanTestData(testData.root)
  }

  @Test
  fun `it accepts member's own organization and private project`() {
    reportAs(
      testData.user,
      mapOf(
        "eventName" to "TEST_EVENT",
        "organizationId" to testData.privateProject.organizationOwner.id,
        "projectId" to testData.privateProject.id,
        "data" to mapOf("test" to "test"),
      ),
    )

    val params = assertPostHogEventReported(postHog, "TEST_EVENT")
    params["organizationId"].assert.isNotNull
    params["organizationName"].assert.isEqualTo(testData.privateProject.organizationOwner.name)
    params["test"].assert.isEqualTo("test")
  }

  @Test
  fun `it accepts organization claim from non-member when the organization owns a public project`() {
    reportAs(
      testData.nonMember,
      mapOf(
        "eventName" to "PUBLIC_ORG_EVENT",
        "organizationId" to testData.publicProject.organizationOwner.id,
      ),
    )

    val params = assertPostHogEventReported(postHog, "PUBLIC_ORG_EVENT")
    params["organizationName"].assert.isEqualTo(testData.publicProject.organizationOwner.name)
  }

  @Test
  fun `it accepts public project claim from non-member`() {
    reportAs(
      testData.nonMember,
      mapOf(
        "eventName" to "PUBLIC_PROJECT_EVENT",
        "organizationId" to testData.publicProject.organizationOwner.id,
        "projectId" to testData.publicProject.id,
      ),
    )

    val params = assertPostHogEventReported(postHog, "PUBLIC_PROJECT_EVENT")
    (params["\$groups"] as Map<*, *>)["project"].assert.isEqualTo(testData.publicProject.id)
  }

  @Test
  fun `it accepts a report from an account whose email is not verified yet`() {
    val oldNeedsVerification = tolgeeProperties.authentication.needsEmailVerification
    tolgeeProperties.authentication.needsEmailVerification = true
    emailTestUtil.initMocks()
    val code =
      executeInNewTransaction {
        emailVerificationService.createForUser(userAccountService.get(testData.nonMember.id))!!.code!!
      }
    try {
      reportAs(
        testData.nonMember,
        mapOf("eventName" to "UNVERIFIED_EVENT", "projectId" to testData.publicProject.id),
      )
      assertPostHogEventReported(postHog, "UNVERIFIED_EVENT")
    } finally {
      executeInNewTransaction { emailVerificationService.verify(testData.nonMember.id, code) }
      tolgeeProperties.authentication.needsEmailVerification = oldNeedsVerification
    }
  }

  @Test
  fun `it does not log an error for non-member claim on organization without public projects`() {
    val logged =
      capturingControllerLog {
        reportAs(
          testData.nonMember,
          mapOf(
            "eventName" to "PRIVATE_ORG_EVENT",
            "organizationId" to testData.noPublicOrg.id,
          ),
        )
      }

    logged.filter { it.level == Level.ERROR }.assert.isEmpty()
  }

  @Test
  fun `it does not log an error for deleted project claim`() {
    val logged =
      capturingControllerLog {
        reportAs(
          testData.user,
          mapOf(
            "eventName" to "DELETED_PROJECT_EVENT",
            "projectId" to testData.deletedPublicProject.id,
          ),
        )
      }

    logged.filter { it.level == Level.ERROR }.assert.isEmpty()
  }

  @Test
  fun `it drops a guest's project-scoped event instead of attributing it to the organization owner`() {
    performPost(
      "/v2/public/business-events/report",
      mapOf("eventName" to "GUEST_PROJECT_EVENT", "projectId" to testData.publicProject.id),
    ).andIsOk

    reportAs(testData.nonMember, mapOf("eventName" to "AFTER_GUEST_EVENT"))
    assertPostHogEventReported(postHog, "AFTER_GUEST_EVENT")
    postHogCaptured("GUEST_PROJECT_EVENT").assert.isFalse()
  }

  @Test
  fun `it keeps server attribution and drops reserved keys from the data map`() {
    val organization = testData.privateProject.organizationOwner
    reportAs(
      testData.user,
      mapOf(
        "eventName" to "DATA_MAP_EVENT",
        "organizationId" to organization.id,
        "data" to
          mapOf(
            "organizationId" to 999999,
            "organizationName" to "Other",
            "glossaryId" to 999999,
            "\$groups" to mapOf("organization" to 999999),
            "\$set_once" to mapOf("email" to "other@example.com"),
            "distinct_id" to "other",
            "token" to "other",
            "keep" to "me",
          ),
      ),
    )

    val params = assertPostHogEventReported(postHog, "DATA_MAP_EVENT")
    params["organizationId"].assert.isEqualTo(organization.id)
    params["organizationName"].assert.isEqualTo(organization.name)
    (params["\$groups"] as Map<*, *>)["organization"].assert.isEqualTo(organization.id)
    params.keys.assert.doesNotContain("glossaryId", "\$set_once", "distinct_id", "token")
    params["keep"].assert.isEqualTo("me")
  }

  @Test
  fun `it does not take attribution from the data map when the server resolves none`() {
    reportAs(
      testData.nonMember,
      mapOf(
        "eventName" to "UNRESOLVED_DATA_MAP_EVENT",
        "data" to mapOf("organizationId" to 999999, "organizationName" to "Other"),
      ),
    )

    val params = assertPostHogEventReported(postHog, "UNRESOLVED_DATA_MAP_EVENT")
    params.keys.assert.doesNotContain("organizationId", "organizationName")
  }

  @Test
  fun `it does not report an event whose name starts with a dollar sign`() {
    reportAs(testData.nonMember, mapOf("eventName" to "\$create_alias"))
    reportAs(testData.nonMember, mapOf("eventName" to "AFTER_DOLLAR_EVENT"))

    publishedEventNames().assert.contains("AFTER_DOLLAR_EVENT").doesNotContain("\$create_alias")
    assertPostHogEventReported(postHog, "AFTER_DOLLAR_EVENT")
  }

  @Test
  fun `server-side events keep dollar-prefixed properties`() {
    businessEventPublisher.publish(
      OnBusinessEventToCaptureEvent(
        eventName = "SERVER_SIDE_EVENT",
        instanceId = "instance",
        data = mapOf("\$ip" to "10.0.0.1"),
      ),
    )

    val params = assertPostHogEventReported(postHog, "SERVER_SIDE_EVENT")
    params["\$ip"].assert.isEqualTo("10.0.0.1")
  }

  private fun publishedEventNames(): List<String> =
    ApplicationEventsHolder
      .getRequiredApplicationEvents()
      .stream(OnBusinessEventToCaptureEvent::class.java)
      .map { it.eventName }
      .toList()

  private fun postHogCaptured(eventName: String): Boolean =
    Mockito.mockingDetails(postHog).invocations.any { it.method.name == "capture" && it.arguments[1] == eventName }

  private fun reportAs(
    user: UserAccount,
    body: Map<String, Any>,
  ) {
    userAccount = user
    performAuthPost("/v2/public/business-events/report", body).andIsOk
  }

  private fun capturingControllerLog(block: () -> Unit): List<ILoggingEvent> {
    val logger = LoggerFactory.getLogger(BusinessEventController::class.java) as Logger
    val appender = ListAppender<ILoggingEvent>().apply { start() }
    logger.addAppender(appender)
    try {
      block()
    } finally {
      logger.detachAppender(appender)
    }
    return appender.list
  }
}
