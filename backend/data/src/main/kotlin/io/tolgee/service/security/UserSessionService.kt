package io.tolgee.service.security

import io.tolgee.component.CurrentDateProvider
import io.tolgee.configuration.SessionBookkeepingExecutor
import io.tolgee.constants.Message
import io.tolgee.exceptions.AuthExpiredException
import io.tolgee.model.UserSession
import io.tolgee.model.enums.AuthAuditEventType
import io.tolgee.model.enums.UserSessionType
import io.tolgee.repository.UserSessionRepository
import io.tolgee.security.authentication.SessionEvictPublisher
import io.tolgee.security.authentication.UserSessionHotCache
import io.tolgee.util.GeoIpResolver
import io.tolgee.util.HibernateSequenceIdProvider
import io.tolgee.util.Logging
import io.tolgee.util.RequestIpProvider
import io.tolgee.util.RequestUserAgentProvider
import io.tolgee.util.runSentryCatching
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.scheduling.annotation.Async
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.transaction.support.TransactionSynchronization
import org.springframework.transaction.support.TransactionSynchronizationManager
import java.util.Date

@Service
class UserSessionService(
  private val userSessionRepository: UserSessionRepository,
  private val authAuditService: AuthAuditService,
  private val currentDateProvider: CurrentDateProvider,
  private val requestIpProvider: RequestIpProvider,
  private val requestUserAgentProvider: RequestUserAgentProvider,
  private val geoIpResolver: GeoIpResolver,
  private val userSessionHotCache: UserSessionHotCache,
  private val sequenceIdProvider: HibernateSequenceIdProvider,
  private val sessionEvictPublisher: SessionEvictPublisher,
) : Logging {
  /**
   * Joins the caller's transaction so a rolled-back sign-up leaves no session behind.
   */
  @Transactional
  fun startSession(
    deviceId: String,
    userAccountId: Long,
    type: UserSessionType,
    actingUserAccountId: Long?,
    expiresAt: Date,
    superExpiresAt: Date?,
  ) {
    val now = currentDateProvider.date
    val ip = requestIpProvider.getTrustedClientIp()
    val location = geoIpResolver.resolve(ip)
    val id = sequenceIdProvider.next()
    userSessionRepository.insertSession(
      id = id,
      now = now,
      deviceId = deviceId,
      userAccountId = userAccountId,
      type = type.name,
      ip = ip,
      userAgent = requestUserAgentProvider.getUserAgent(),
      expiresAt = expiresAt,
      superExpiresAt = superExpiresAt,
      actingUserAccountId = actingUserAccountId,
      countryCode = location?.countryCode,
      country = location?.country,
      city = location?.city,
    )

    authAuditService.record(
      type = startEventType(actingUserAccountId),
      userAccountId = userAccountId,
      actingUserAccountId = actingUserAccountId,
      deviceId = deviceId,
      targetId = id,
      data = mutableMapOf("sessionType" to type.name),
    )
  }

  @Transactional
  fun refreshSession(
    deviceId: String,
    userAccountId: Long,
    actingUserAccountId: Long?,
    expiresAt: Date,
    superExpiresAt: Date?,
  ) {
    val ip = requestIpProvider.getTrustedClientIp()
    val location = geoIpResolver.resolve(ip)
    val refreshed =
      userSessionRepository.refreshSession(
        now = currentDateProvider.date,
        deviceId = deviceId,
        ip = ip,
        userAgent = requestUserAgentProvider.getUserAgent(),
        expiresAt = expiresAt,
        superExpiresAt = superExpiresAt,
        countryCode = location?.countryCode,
        country = location?.country,
        city = location?.city,
      )
    if (refreshed == 0) throw AuthExpiredException(Message.EXPIRED_JWT_TOKEN)

    val session = userSessionRepository.findByDeviceId(deviceId)
    authAuditService.record(
      type = AuthAuditEventType.TOKEN_REFRESH,
      userAccountId = userAccountId,
      actingUserAccountId = actingUserAccountId,
      deviceId = deviceId,
      targetId = session?.id,
      data = mutableMapOf("sessionType" to session?.type?.name),
    )
    // cached entries hold the old expiry and super-token window
    scheduleEviction(listOf(deviceId))
  }

  fun findActive(
    userAccountId: Long,
    pageable: Pageable,
  ): Page<UserSession> =
    userSessionRepository.findActive(
      userAccountId = userAccountId,
      now = currentDateProvider.date,
      impersonationType = UserSessionType.IMPERSONATION,
      pageable = pageable,
    )

  fun find(id: Long): UserSession? = userSessionRepository.findById(id).orElse(null)

  fun findByDeviceId(deviceId: String): UserSession? = userSessionRepository.findByDeviceId(deviceId)

  @Transactional
  fun revoke(
    session: UserSession,
    revokedById: Long,
  ) {
    revokeAll(listOf(session), revokedById)
  }

  /**
   * Leaves impersonations of this user alive (the owner never sees them, so cannot ask to end them),
   * but ends the impersonations this user started.
   */
  @Transactional
  fun revokeAllOthers(
    userAccountId: Long,
    currentDeviceId: String?,
    revokedById: Long,
  ): Int {
    val sessions =
      userSessionRepository.findRevocableByOwner(
        userAccountId = userAccountId,
        // a PAT or OAuth access token has no device of its own, so nothing is exempt from the sweep
        exceptDeviceId = currentDeviceId ?: "",
        impersonationType = UserSessionType.IMPERSONATION,
        now = currentDateProvider.date,
      )
    return revokeAll(sessions, revokedById)
  }

  @Transactional
  fun revokeAllLive(
    userAccountId: Long,
    exceptDeviceId: String?,
    revokedById: Long,
  ): Int {
    val sessions =
      userSessionRepository.findAllLiveExcept(
        userAccountId = userAccountId,
        exceptDeviceId = exceptDeviceId ?: "",
        now = currentDateProvider.date,
      )
    return revokeAll(sessions, revokedById)
  }

  @Transactional
  fun revokeCurrent(
    userAccountId: Long,
    deviceId: String?,
    revokedById: Long,
  ) {
    deviceId ?: return
    val session = userSessionRepository.findByDeviceId(deviceId) ?: return
    if (session.userAccountId != userAccountId) return
    revokeAll(listOf(session), revokedById)
  }

  @Async(SessionBookkeepingExecutor.BEAN_NAME)
  @Transactional
  fun updateLastUsedAsync(
    deviceId: String,
    date: Date,
  ) {
    runSentryCatching {
      userSessionRepository.updateLastUsed(deviceId, date)
    }
  }

  private fun revokeAll(
    sessions: List<UserSession>,
    revokedById: Long,
  ): Int {
    val revocable = sessions.filter { it.revokedAt == null }
    if (revocable.isEmpty()) return 0

    val now = currentDateProvider.date
    userSessionRepository.revokeAllByIdIn(revocable.map { it.id }, now, revokedById)

    revocable.forEach {
      authAuditService.record(
        type = AuthAuditEventType.SESSION_REVOKED,
        userAccountId = it.userAccountId,
        deviceId = it.deviceId,
        targetId = it.id,
      )
    }

    scheduleEviction(revocable.map { it.deviceId })
    return revocable.size
  }

  /**
   * Evicting before the revocation commits would let a concurrent request re-cache the row as still
   * active, so the eviction waits for the commit.
   */
  private fun scheduleEviction(deviceIds: List<String>) {
    TransactionSynchronizationManager.registerSynchronization(
      object : TransactionSynchronization {
        override fun afterCommit() {
          deviceIds.forEach {
            userSessionHotCache.evict(it)
            sessionEvictPublisher.publish(it)
          }
        }
      },
    )
  }

  private fun startEventType(actingUserAccountId: Long?): AuthAuditEventType {
    if (actingUserAccountId != null) return AuthAuditEventType.IMPERSONATION
    return AuthAuditEventType.LOGIN
  }
}
