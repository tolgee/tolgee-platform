package io.tolgee.repository.notification

import java.util.Date

data class PendingRevision(
  val revisionId: Long,
  val projectId: Long,
  val cursorEntityClass: String?,
  val cursorEntityId: Long?,
)

data class DueItem(
  val id: Long,
  val type: String,
  val itemId: Long,
  val keyId: Long,
  val languageId: Long,
  val createdAt: Date,
  val flagWaitSince: Date?,
  val qaStale: Boolean,
  val aiReviewPending: Boolean,
  val cleared: Boolean,
  val authorId: Long?,
  val systemActor: String?,
)

data class FlagWait(
  val id: Long,
  val since: Date,
  val recheckAfter: Date,
)

data class JobWait(
  val id: Long,
  val jobId: Long,
  val limitAt: Date,
)

data class ProjectRecheck(
  val projectId: Long,
  val earliest: Date,
)

data class ExpandedPage(
  val rowCount: Int,
  val lastRevisionId: Long?,
  val lastEntityClass: String?,
  val lastEntityId: Long?,
)

/** Expansion goes in (revision, entity class, entity id) order; [START] is before every row. */
data class ExpansionCursor(
  val revisionId: Long,
  val entityClass: String,
  val entityId: Long,
) {
  companion object {
    val START = ExpansionCursor(Long.MIN_VALUE, "", Long.MIN_VALUE)
  }
}

data class ProjectPendingTimes(
  val projectId: Long,
  val oldest: Date,
  val newest: Date,
  val revisions: Long,
)
