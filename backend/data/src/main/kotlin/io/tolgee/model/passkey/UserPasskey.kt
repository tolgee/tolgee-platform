package io.tolgee.model.passkey

import io.tolgee.model.StandardAuditModel
import io.tolgee.model.UserAccount
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.FetchType
import jakarta.persistence.Index
import jakarta.persistence.JoinColumn
import jakarta.persistence.ManyToOne
import jakarta.persistence.Table
import jakarta.persistence.UniqueConstraint
import org.hibernate.annotations.JdbcTypeCode
import org.hibernate.annotations.OnDelete
import org.hibernate.annotations.OnDeleteAction
import org.hibernate.type.SqlTypes
import java.util.Date

@Entity
@Table(
  name = "user_passkey",
  uniqueConstraints = [
    UniqueConstraint(columnNames = ["credential_id"], name = "user_passkey_credential_id_unique"),
  ],
  indexes = [
    Index(columnList = "user_account_id"),
  ],
)
class UserPasskey : StandardAuditModel() {
  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "user_account_id", nullable = false)
  @OnDelete(action = OnDeleteAction.CASCADE)
  lateinit var userAccount: UserAccount

  @Column(name = "credential_id", columnDefinition = "bytea", nullable = false)
  var credentialId: ByteArray = byteArrayOf()

  @Column(name = "attested_credential_data", columnDefinition = "bytea", nullable = false)
  var attestedCredentialData: ByteArray = byteArrayOf()

  @Column(name = "sign_count", nullable = false)
  var signCount: Long = 0

  @Column(name = "uv_initialized", nullable = false)
  var uvInitialized: Boolean = false

  @Column(name = "backup_eligible", nullable = false)
  var backupEligible: Boolean = false

  @Column(name = "backup_state", nullable = false)
  var backupState: Boolean = false

  @JdbcTypeCode(SqlTypes.ARRAY)
  @Column(name = "transports", columnDefinition = "text[]")
  var transports: List<String> = emptyList()

  @Column(name = "aaguid")
  var aaguid: String? = null

  @Column(name = "name", nullable = false)
  var name: String = ""

  @Column(name = "last_used_at")
  var lastUsedAt: Date? = null
}
