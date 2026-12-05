package io.tolgee.development.testDataBuilder.builders

import io.tolgee.model.QuickStart

class QuickStartBuilder(
  val userAccountBuilder: UserAccountBuilder,
) : BaseEntityDataBuilder<QuickStart, QuickStartBuilder>() {
  override var self: QuickStart =
    QuickStart(userAccountBuilder.self).apply {
      userAccountBuilder.defaultOrganizationOrNull()?.let { organization = it }
    }
}
