package io.tolgee.hateoas.ee.gitIntegration

import com.fasterxml.jackson.annotation.JsonProperty

class GitBranchModel(
  val name: String,
  @get:JsonProperty("isProtected")
  val isProtected: Boolean,
)
