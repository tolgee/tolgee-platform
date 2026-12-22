package io.tolgee.model

import jakarta.persistence.Entity
import jakarta.persistence.FetchType
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.OneToOne
import jakarta.persistence.Table
import jakarta.validation.constraints.Email
import jakarta.validation.constraints.NotBlank
import org.hibernate.annotations.ColumnDefault

@Entity
@Table(uniqueConstraints = [])
data class EmailVerification(
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  var id: Long? = null,
  @param:NotBlank
  var code: String? = null,
  @param:Email
  var newEmail: String? = null,
) : AuditModel() {
  @ColumnDefault("false")
  var verifiedBeforeEmailChange: Boolean = false

  @Suppress("JoinDeclarationAndAssignment")
  @OneToOne(optional = false, fetch = FetchType.LAZY)
  lateinit var userAccount: UserAccount

  constructor(
    id: Long? = null,
    @NotBlank code: String,
    userAccount: UserAccount,
    newEmail: String? = null,
  ) :
    this(id = id, code = code, newEmail = newEmail) {
    this.userAccount = userAccount
  }
}
