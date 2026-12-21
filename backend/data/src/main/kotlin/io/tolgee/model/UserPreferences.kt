package io.tolgee.model

import io.hypersistence.utils.hibernate.type.json.JsonBinaryType
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.FetchType
import jakarta.persistence.Id
import jakarta.persistence.Index
import jakarta.persistence.JoinColumn
import jakarta.persistence.ManyToOne
import jakarta.persistence.MapsId
import jakarta.persistence.OneToOne
import jakarta.persistence.Table
import org.hibernate.annotations.ColumnDefault
import org.hibernate.annotations.Type
import java.util.Date

@Entity
@Table(
  indexes = [
    Index(columnList = "preferred_organization_id"),
  ],
)
class UserPreferences(
  @OneToOne
  @MapsId
  @JoinColumn(name = "user_account_id")
  var userAccount: UserAccount,
) : AuditModel() {
  constructor(userAccount: UserAccount, preferredOrganization: Organization?) : this(userAccount) {
    this.preferredOrganization = preferredOrganization
  }

  var language: String? = null

  @Column(length = 64)
  var timeZone: String? = null

  @ManyToOne(fetch = FetchType.LAZY)
  var preferredOrganization: Organization? = null

  @Id
  @Column(name = "user_account_id")
  var id: Long = 0

  /**
   * Storage of custom user data in JSON format.
   * Can be manipulated from the frontend.
   */
  @Type(JsonBinaryType::class)
  @Column(columnDefinition = "jsonb")
  var storageJson: Map<String, Any>? = mutableMapOf()

  /** Hibernate must never write this column: native jsonb updates in UserPreferencesRepository own it. */
  @Type(JsonBinaryType::class)
  @Column(columnDefinition = "jsonb", insertable = false, updatable = false)
  var projectStorageJson: Map<String, Any>? = null

  @Column(name = "passkey_prompt_sign_in_skipped_at")
  var passkeyPromptSignInSkippedAt: Date? = null

  @Column(name = "passkey_prompt_step_up_skipped_at")
  var passkeyPromptStepUpSkippedAt: Date? = null

  @Column(name = "passkey_prompt_sign_in_skip_count", nullable = false)
  @ColumnDefault("0")
  var passkeyPromptSignInSkipCount: Int = 0

  @Column(name = "passkey_prompt_step_up_skip_count", nullable = false)
  @ColumnDefault("0")
  var passkeyPromptStepUpSkipCount: Int = 0
}
