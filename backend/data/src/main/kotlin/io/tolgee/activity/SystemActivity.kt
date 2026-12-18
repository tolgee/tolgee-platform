package io.tolgee.activity

import io.tolgee.activity.data.ActivityType
import io.tolgee.model.EntityWithId
import io.tolgee.model.enums.SystemActor
import kotlin.reflect.KClass

/** An activity entry for something that is not a change of an entity. */
class SystemActivity(
  val type: ActivityType,
  val actor: SystemActor,
  val projectId: Long,
  val organizationId: Long,
  val meta: MutableMap<String, Any?>,
  val entityClass: KClass<out EntityWithId>,
  val entityId: Long,
  val branchId: Long?,
)
