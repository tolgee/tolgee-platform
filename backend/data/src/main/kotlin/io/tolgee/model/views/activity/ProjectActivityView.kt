package io.tolgee.model.views.activity

import io.tolgee.activity.data.ActivityType
import io.tolgee.model.enums.SystemActor

class ProjectActivityView(
  val revisionId: Long,
  val projectId: Long? = null,
  val timestamp: Long,
  val type: ActivityType,
  var authorId: Long? = null,
  var authorName: String? = null,
  var authorUsername: String? = null,
  var authorAvatarHash: String? = null,
  val authorDeleted: Boolean = false,
  val actingAuthorId: Long? = null,
  val actingAuthorName: String? = null,
  val actingAuthorUsername: String? = null,
  val actingAuthorAvatarHash: String? = null,
  val actingAuthorDeleted: Boolean = false,
  val systemActor: SystemActor? = null,
  var modifications: List<ModifiedEntityView>? = null,
  val meta: Map<String, Any?>? = null,
  val counts: MutableMap<String, Long>? = null,
  val params: Any? = null,
)
