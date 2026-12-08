package io.tolgee.model.notifications

import io.hypersistence.utils.hibernate.type.json.JsonBinaryType
import io.tolgee.model.Project
import io.tolgee.model.UserAccount
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.FetchType
import jakarta.persistence.Id
import jakarta.persistence.IdClass
import jakarta.persistence.ManyToOne
import org.hibernate.annotations.ColumnDefault
import org.hibernate.annotations.Type
import java.io.Serializable

/** Group name → channel name → on. */
typealias NotificationOverrides = Map<String, Map<String, Boolean>>

@Entity
@IdClass(NotificationProjectSettingId::class)
class NotificationProjectSetting(
  @Id
  @ManyToOne(fetch = FetchType.LAZY)
  var user: UserAccount,
  @Id
  @ManyToOne(fetch = FetchType.LAZY)
  var project: Project,
) : Serializable {
  @ColumnDefault("false")
  var muted: Boolean = false

  @Type(JsonBinaryType::class)
  @Column(columnDefinition = "jsonb")
  var languageIds: List<Long>? = null

  @Type(JsonBinaryType::class)
  @Column(columnDefinition = "jsonb")
  var overrides: NotificationOverrides? = null
}

data class NotificationProjectSettingId(
  val user: Long? = null,
  val project: Long? = null,
) : Serializable
