package io.tolgee.ee.api.v2.hateoas.model.assistant

import io.tolgee.model.assistant.AssistantMessage
import org.springframework.hateoas.RepresentationModel

data class AssistantConversationModel(
  val id: Long,
  val title: String,
  val projectId: Long?,
  val provider: String?,
  val messages: List<AssistantMessage>,
) : RepresentationModel<AssistantConversationModel>()
