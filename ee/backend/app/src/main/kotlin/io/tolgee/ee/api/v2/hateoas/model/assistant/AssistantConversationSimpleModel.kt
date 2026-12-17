package io.tolgee.ee.api.v2.hateoas.model.assistant

import org.springframework.hateoas.RepresentationModel
import java.util.Date

data class AssistantConversationSimpleModel(
  val id: Long,
  val title: String,
  val projectId: Long?,
  val updatedAt: Date?,
) : RepresentationModel<AssistantConversationSimpleModel>()
