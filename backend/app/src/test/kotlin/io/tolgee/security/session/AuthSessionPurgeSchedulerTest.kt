package io.tolgee.security.session

import io.tolgee.AbstractSpringTest
import io.tolgee.component.SchedulingManager
import io.tolgee.configuration.tolgee.TolgeeProperties
import io.tolgee.development.testDataBuilder.data.AuthSessionPurgeTestData
import io.tolgee.repository.AuthAuditEventRepository
import io.tolgee.repository.UserSessionRepository
import io.tolgee.service.security.AuthSessionPurgeScheduler
import io.tolgee.testing.assert
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.clearInvocations
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import java.time.Duration
import java.util.Date

/**
 * Deliberately not an [io.tolgee.testing.AuthorizedControllerTest]: its clock overrides refresh the
 * JWT, which would write fresh sessions and audit events in the middle of the purge assertions.
 */
@SpringBootTest
class AuthSessionPurgeSchedulerTest : AbstractSpringTest() {
  @Autowired
  lateinit var scheduler: AuthSessionPurgeScheduler

  @Autowired
  lateinit var userSessionRepository: UserSessionRepository

  @Autowired
  lateinit var authAuditEventRepository: AuthAuditEventRepository

  @Autowired
  lateinit var lockingProvider: io.tolgee.component.LockingProvider

  private var originalPurgeEnabled: Boolean = true

  lateinit var testData: AuthSessionPurgeTestData

  @BeforeEach
  fun setup() {
    originalPurgeEnabled = tolgeeProperties.authentication.sessionAudit.purgeEnabled
    setForcedDate(Date())
    val sessionAudit = tolgeeProperties.authentication.sessionAudit
    testData =
      AuthSessionPurgeTestData(
        now = currentDateProvider.date,
        sessionRetentionDays = sessionAudit.expiredSessionRetentionDays.toInt(),
        auditEventRetentionDays = sessionAudit.auditEventRetentionDays.toInt(),
        oldAuditEventCount = AuthSessionPurgeScheduler.BATCH_SIZE + 1,
      )
    testDataService.saveTestData(testData.root)
  }

  @AfterEach
  fun cleanup() {
    tolgeeProperties.authentication.sessionAudit.purgeEnabled = originalPurgeEnabled
    clearForcedDate()
    testDataService.cleanTestData(testData.root)
  }

  @Test
  fun `purges only what is past retention`() {
    scheduler.purge()

    userSessionRepository.findByDeviceId(testData.expiredPastRetentionSession.deviceId).assert.isNull()
    userSessionRepository.findByDeviceId(testData.recentlyExpiredSession.deviceId).assert.isNotNull
    userSessionRepository.findByDeviceId(testData.revokedUnexpiredSession.deviceId).assert.isNotNull
  }

  @Test
  fun `purges audit events past retention across more than one batch`() {
    scheduler.purge()

    authAuditEventRepository
      .findAll()
      .filter { it.attemptedUsername == AuthSessionPurgeTestData.OLD_AUDIT_EVENT_USERNAME }
      .assert
      .isEmpty()
  }

  @Test
  fun `registers the scheduled task only when purging is enabled`() {
    val period = Duration.ofMillis(tolgeeProperties.authentication.sessionAudit.purgeDelayMs)
    val schedulingManagerMock = mock<SchedulingManager>()

    schedulerWith(schedulingManagerMock, purgeEnabled = true).schedulePurge()
    verify(schedulingManagerMock, times(1)).scheduleWithFixedDelay(any(), eq(period))

    clearInvocations(schedulingManagerMock)
    schedulerWith(schedulingManagerMock, purgeEnabled = false).schedulePurge()
    verify(schedulingManagerMock, never()).scheduleWithFixedDelay(any(), eq(period))
  }

  private fun schedulerWith(
    schedulingManager: SchedulingManager,
    purgeEnabled: Boolean,
  ): AuthSessionPurgeScheduler {
    val properties = TolgeeProperties()
    properties.authentication.sessionAudit.purgeEnabled = purgeEnabled
    properties.authentication.sessionAudit.purgeDelayMs = tolgeeProperties.authentication.sessionAudit.purgeDelayMs
    return AuthSessionPurgeScheduler(
      userSessionRepository,
      authAuditEventRepository,
      properties,
      currentDateProvider,
      lockingProvider,
      platformTransactionManager,
      schedulingManager,
    )
  }
}
