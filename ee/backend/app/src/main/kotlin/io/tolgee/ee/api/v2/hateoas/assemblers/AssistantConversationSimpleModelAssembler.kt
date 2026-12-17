package io.tolgee.ee.api.v2.hateoas.assemblers

import io.tolgee.dtos.AssistantConversationListItem
import io.tolgee.ee.api.v2.controllers.AssistantController
import io.tolgee.ee.api.v2.hateoas.model.assistant.AssistantConversationSimpleModel
import org.springframework.hateoas.server.mvc.RepresentationModelAssemblerSupport
import org.springframework.stereotype.Component

@Component
class AssistantConversationSimpleModelAssembler :
  RepresentationModelAssemblerSupport<AssistantConversationListItem, AssistantConversationSimpleModel>(
    AssistantController::class.java,
    AssistantConversationSimpleModel::class.java,
  ) {
  override fun toModel(item: AssistantConversationListItem) =
    AssistantConversationSimpleModel(item.id, item.title, item.projectId, item.updatedAt)
}
