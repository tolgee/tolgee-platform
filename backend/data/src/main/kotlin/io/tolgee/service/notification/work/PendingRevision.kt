package io.tolgee.service.notification.work

data class PendingRevision(
  val revisionId: Long,
  val projectId: Long,
  val cursorEntityClass: String?,
  val cursorEntityId: Long?,
)
