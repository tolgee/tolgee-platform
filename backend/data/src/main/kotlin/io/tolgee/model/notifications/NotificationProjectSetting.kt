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

  /**
   * Group name → channel name → on. Not enum keys: Jackson reads an enum-keyed map as `EnumMap`, and
   * JsonBinaryType then fails to copy it ("Cannot construct EnumMap; generic (key) type not available").
   */
  @Type(JsonBinaryType::class)
  @Column(columnDefinition = "jsonb")
  var overrides: Map<String, Map<String, Boolean>>? = null
}

data class NotificationProjectSettingId(
  val user: Long? = null,
  val project: Long? = null,
) : Serializable
