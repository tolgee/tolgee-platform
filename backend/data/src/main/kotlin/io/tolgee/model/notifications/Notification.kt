package io.tolgee.model.notifications

import io.hypersistence.utils.hibernate.type.json.JsonBinaryType
import io.tolgee.model.Project
import io.tolgee.model.StandardAuditModel
import io.tolgee.model.UserAccount
import io.tolgee.model.task.Task
import io.tolgee.model.translation.TranslationComment
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.FetchType
import jakarta.persistence.Index
import jakarta.persistence.ManyToOne
import jakarta.persistence.Table
import org.hibernate.annotations.ColumnDefault
import org.hibernate.annotations.OnDelete
import org.hibernate.annotations.OnDeleteAction
import org.hibernate.annotations.Type
import java.util.Date

@Entity
@Table(
  indexes = [
    Index(columnList = "user_id"),
    Index(columnList = "linked_comment_id"),
  ],
)
class Notification : StandardAuditModel() {
  @ManyToOne(fetch = FetchType.LAZY)
  lateinit var user: UserAccount

  @Enumerated(EnumType.STRING)
  @ColumnDefault("TASK_ASSIGNED")
  var type: NotificationType = NotificationType.TASK_ASSIGNED

  @ManyToOne(fetch = FetchType.LAZY)
  var project: Project? = null

  @ManyToOne(fetch = FetchType.LAZY)
  var originatingUser: UserAccount? = null

  @ManyToOne(fetch = FetchType.LAZY)
  var linkedTask: Task? = null

  @ManyToOne(fetch = FetchType.LAZY)
  @OnDelete(action = OnDeleteAction.CASCADE)
  var linkedComment: TranslationComment? = null
  var gitRepository: String? = null

  var gitBranch: String? = null

  @ColumnDefault("false")
  var seen: Boolean = false

  @ColumnDefault("0")
  var number: Int = 0

  @Type(JsonBinaryType::class)
  @Column(columnDefinition = "jsonb")
  var reasonCounts: Map<String, Int>? = null

  var startedAt: Date? = null

  var endedAt: Date? = null
}
