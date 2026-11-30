package io.tolgee.model.passkey

import io.tolgee.model.AuditModel
import io.tolgee.model.UserAccount
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.FetchType
import jakarta.persistence.Id
import jakarta.persistence.Index
import jakarta.persistence.JoinColumn
import jakarta.persistence.ManyToOne
import jakarta.persistence.Table
import org.hibernate.annotations.OnDelete
import org.hibernate.annotations.OnDeleteAction
import java.util.Date

@Entity
@Table(
  name = "webauthn_challenge",
  indexes = [
    Index(columnList = "user_account_id"),
    Index(columnList = "expires_at"),
  ],
)
class WebauthnChallenge : AuditModel() {
  @Id
  @Column(name = "id", nullable = false)
  var id: String = ""

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "user_account_id", nullable = false)
  @OnDelete(action = OnDeleteAction.CASCADE)
  lateinit var userAccount: UserAccount

  @Column(name = "challenge", columnDefinition = "bytea", nullable = false)
  var challenge: ByteArray = byteArrayOf()

  @Enumerated(EnumType.STRING)
  @Column(name = "type", nullable = false)
  var type: WebauthnChallengeType = WebauthnChallengeType.AUTHENTICATION

  @Column(name = "expires_at", nullable = false)
  var expiresAt: Date = Date()
}
