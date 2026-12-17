package io.tolgee.model.assistant

import io.hypersistence.utils.hibernate.type.json.JsonBinaryType
import io.tolgee.model.Organization
import io.tolgee.model.Project
import io.tolgee.model.StandardAuditModel
import io.tolgee.model.UserAccount
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.FetchType
import jakarta.persistence.Index
import jakarta.persistence.ManyToOne
import jakarta.persistence.Table
import jakarta.persistence.Version
import org.hibernate.annotations.Type

@Entity
@Table(
  name = "assistant_conversation",
  indexes = [Index(columnList = "user_account_id, organization_id")],
)
class AssistantConversation : StandardAuditModel() {
  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  lateinit var userAccount: UserAccount

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  lateinit var organization: Organization

  @ManyToOne(fetch = FetchType.LAZY)
  var project: Project? = null

  var title: String = ""

  var provider: String? = null

  @Type(JsonBinaryType::class)
  @Column(columnDefinition = "jsonb", nullable = false)
  var messages: MutableList<AssistantMessage> = mutableListOf()

  @Version
  var version: Long = 0
}
