package io.tolgee.repository

import io.tolgee.model.UserSession
import io.tolgee.model.enums.UserSessionType
import org.springframework.context.annotation.Lazy
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import org.springframework.stereotype.Repository
import java.util.Date

@Repository
@Lazy
interface UserSessionRepository : JpaRepository<UserSession, Long> {
  fun findByDeviceId(deviceId: String): UserSession?

  /**
   * Impersonation sessions are left out: support access is not disclosed to the account owner.
   */
  @Query(
    """
    select us from UserSession us
    where us.userAccountId = :userAccountId
      and us.revokedAt is null
      and us.expiresAt > :now
      and us.type <> :impersonationType
    order by coalesce(us.lastUsedAt, us.createdAt) desc
    """,
  )
  fun findActive(
    @Param("userAccountId") userAccountId: Long,
    @Param("now") now: Date,
    @Param("impersonationType") impersonationType: UserSessionType,
    pageable: Pageable,
  ): Page<UserSession>

  @Query(
    """
    select us from UserSession us
    where (
        (us.userAccountId = :userAccountId and us.type <> :impersonationType)
          or us.actingUserAccountId = :userAccountId
      )
      and us.revokedAt is null
      and us.expiresAt > :now
      and us.deviceId <> :exceptDeviceId
    """,
  )
  fun findRevocableByOwner(
    @Param("userAccountId") userAccountId: Long,
    @Param("exceptDeviceId") exceptDeviceId: String,
    @Param("impersonationType") impersonationType: UserSessionType,
    @Param("now") now: Date,
  ): List<UserSession>

  @Query(
    """
    select us from UserSession us
    where (us.userAccountId = :userAccountId or us.actingUserAccountId = :userAccountId)
      and us.revokedAt is null
      and us.expiresAt > :now
      and us.deviceId <> :exceptDeviceId
    """,
  )
  fun findAllLiveExcept(
    @Param("userAccountId") userAccountId: Long,
    @Param("exceptDeviceId") exceptDeviceId: String,
    @Param("now") now: Date,
  ): List<UserSession>

  @Modifying
  @Query(
    """
    update UserSession us
    set us.revokedAt = :now, us.revokedById = :revokedById, us.updatedAt = :now
    where us.id in :ids and us.revokedAt is null
    """,
  )
  fun revokeAllByIdIn(
    @Param("ids") ids: Collection<Long>,
    @Param("now") now: Date,
    @Param("revokedById") revokedById: Long,
  ): Int

  @Modifying
  @Query(
    """
    update UserSession us set us.lastUsedAt = :date
    where us.deviceId = :deviceId and us.revokedAt is null
    """,
  )
  fun updateLastUsed(
    @Param("deviceId") deviceId: String,
    @Param("date") date: Date,
  ): Int

  @Modifying(flushAutomatically = true)
  @Query(
    value = """
    insert into user_session
      (id, created_at, updated_at, device_id, user_account_id, type, ip, user_agent, expires_at,
       super_expires_at, acting_user_account_id, country_code, country, city)
    values
      (:id, :now, :now, :deviceId, :userAccountId, :type, :ip, :userAgent, :expiresAt,
       :superExpiresAt, :actingUserAccountId, :countryCode, :country, :city)
    """,
    nativeQuery = true,
  )
  fun insertSession(
    @Param("id") id: Long,
    @Param("now") now: Date,
    @Param("deviceId") deviceId: String,
    @Param("userAccountId") userAccountId: Long,
    @Param("type") type: String,
    @Param("ip") ip: String?,
    @Param("userAgent") userAgent: String?,
    @Param("expiresAt") expiresAt: Date,
    @Param("superExpiresAt") superExpiresAt: Date?,
    @Param("actingUserAccountId") actingUserAccountId: Long?,
    @Param("countryCode") countryCode: String?,
    @Param("country") country: String?,
    @Param("city") city: String?,
  )

  @Modifying(flushAutomatically = true)
  @Query(
    value = """
    update user_session set
      expires_at = :expiresAt,
      super_expires_at = :superExpiresAt,
      ip = :ip,
      user_agent = :userAgent,
      country_code = :countryCode,
      country = :country,
      city = :city,
      last_refreshed_at = :now,
      updated_at = :now
    where device_id = :deviceId and revoked_at is null
    """,
    nativeQuery = true,
  )
  fun refreshSession(
    @Param("now") now: Date,
    @Param("deviceId") deviceId: String,
    @Param("ip") ip: String?,
    @Param("userAgent") userAgent: String?,
    @Param("expiresAt") expiresAt: Date,
    @Param("superExpiresAt") superExpiresAt: Date?,
    @Param("countryCode") countryCode: String?,
    @Param("country") country: String?,
    @Param("city") city: String?,
  ): Int

  @Query("select us.id from UserSession us where us.expiresAt < :cutoff and us.id > :afterId order by us.id")
  fun findIdsToPurge(
    @Param("cutoff") cutoff: Date,
    @Param("afterId") afterId: Long,
    pageable: Pageable,
  ): List<Long>

  fun deleteAllByIdIn(ids: Collection<Long>)

  fun deleteAllByUserAccountId(userAccountId: Long)
}
