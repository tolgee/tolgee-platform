package io.tolgee.ee.api.v2.hateoas.model.assistant

import io.tolgee.model.enums.LlmProviderType
import org.springframework.hateoas.RepresentationModel

data class AssistantInfoModel(
  val enabled: Boolean,
  val providers: List<AssistantProviderModel>,
  val usedCredits: Long,
  val creditLimit: Long?,
) : RepresentationModel<AssistantInfoModel>()

data class AssistantProviderModel(
  val name: String,
  val type: LlmProviderType,
)
