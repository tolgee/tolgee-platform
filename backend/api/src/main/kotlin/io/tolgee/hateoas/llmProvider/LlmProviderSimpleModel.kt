package io.tolgee.hateoas.llmProvider

import io.swagger.v3.oas.annotations.media.Schema
import io.tolgee.model.enums.LlmProviderType
import org.springframework.hateoas.RepresentationModel
import org.springframework.hateoas.server.core.Relation

@Relation(collectionRelation = "providers", itemRelation = "provider")
open class LlmProviderSimpleModel(
  var name: String,
  var source: String?,
  var type: LlmProviderType,
  var tokenPriceInCreditsInput: Double?,
  var tokenPriceInCreditsOutput: Double?,
  @field:Schema(description = "Company that runs the model. Null when the server configuration doesn't say.")
  var operatedBy: String? = null,
  @field:Schema(description = "Where the model runs, e.g. `EU`. Null when the server configuration doesn't say.")
  var hostedIn: String? = null,
  @field:Schema(
    description =
      "Name of the concrete provider the server default (\"default\" provider) currently resolves to. " +
        "It is only set on the synthetic \"default\" entry and is always null for concrete providers. " +
        "Clients can rely on non-null resolvesToName to identify the server-default entry.",
  )
  var resolvesToName: String? = null,
) : RepresentationModel<LlmProviderModel>()
