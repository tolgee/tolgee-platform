package io.tolgee.model.assistant

import io.tolgee.model.Organization
import io.tolgee.model.StandardAuditModel
import io.tolgee.model.UserAccount
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.FetchType
import jakarta.persistence.ManyToOne
import jakarta.persistence.Table
import jakarta.persistence.UniqueConstraint

@Entity
@Table(
  name = "assistant_usage",
  uniqueConstraints = [UniqueConstraint(columnNames = ["user_account_id", "organization_id", "period"])],
)
class AssistantUsage : StandardAuditModel() {
  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  lateinit var userAccount: UserAccount

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  lateinit var organization: Organization

  lateinit var period: String

  @Column(name = "credits")
  var creditsInCents: Long = 0
}
