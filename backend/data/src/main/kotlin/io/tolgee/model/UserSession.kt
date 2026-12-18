package io.tolgee.model

import io.tolgee.model.enums.UserSessionType
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.Index
import jakarta.persistence.Table
import jakarta.persistence.Temporal
import jakarta.persistence.TemporalType
import jakarta.persistence.UniqueConstraint
import java.util.Date

/**
 * One row per device lineage: a token refresh keeps the device id and updates this row, so revoking
 * it kills every token ever minted for that device.
 */
@Entity
@Table(
  name = "user_session",
  uniqueConstraints = [
    UniqueConstraint(
      columnNames = ["device_id"],
      name = "user_session_device_id",
    ),
  ],
  indexes = [
    Index(name = "user_session_user_account_id", columnList = "user_account_id"),
    Index(name = "user_session_acting_user_account_id", columnList = "acting_user_account_id"),
    Index(name = "user_session_expires_at", columnList = "expires_at"),
  ],
)
class UserSession : StandardAuditModel() {
  @Column(name = "device_id", nullable = false, length = 36)
  lateinit var deviceId: String

  @Column(name = "user_account_id", nullable = false)
  var userAccountId: Long = 0

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 50)
  var type: UserSessionType = UserSessionType.UNKNOWN

  @Column(length = 64)
  var ip: String? = null

  @Column(name = "user_agent", length = 255)
  var userAgent: String? = null

  @Column(name = "country_code", length = 2)
  var countryCode: String? = null

  @Column(length = 255)
  var country: String? = null

  @Column(length = 255)
  var city: String? = null

  @Temporal(TemporalType.TIMESTAMP)
  @Column(name = "expires_at", nullable = false)
  lateinit var expiresAt: Date

  /**
   * The token's super-token claim counts only until this moment: a token forged with a leaked signing
   * key cannot grant itself super powers the server never handed out.
   */
  @Temporal(TemporalType.TIMESTAMP)
  @Column(name = "super_expires_at")
  var superExpiresAt: Date? = null

  @Temporal(TemporalType.TIMESTAMP)
  @Column(name = "last_refreshed_at")
  var lastRefreshedAt: Date? = null

  @Temporal(TemporalType.TIMESTAMP)
  @Column(name = "last_used_at")
  var lastUsedAt: Date? = null

  @Temporal(TemporalType.TIMESTAMP)
  @Column(name = "revoked_at")
  var revokedAt: Date? = null

  @Column(name = "revoked_by_id")
  var revokedById: Long? = null

  /**
   * The impersonator, for sessions started by impersonation.
   */
  @Column(name = "acting_user_account_id")
  var actingUserAccountId: Long? = null
}
