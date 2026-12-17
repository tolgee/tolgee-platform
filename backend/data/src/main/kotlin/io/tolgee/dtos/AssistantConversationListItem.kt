package io.tolgee.dtos

import java.util.Date

data class AssistantConversationListItem(
  val id: Long,
  val title: String,
  val projectId: Long?,
  val updatedAt: Date?,
)
