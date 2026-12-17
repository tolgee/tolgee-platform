package io.tolgee.development.testDataBuilder.builders

import io.tolgee.model.AuthAuditEvent

class AuthAuditEventBuilder : BaseEntityDataBuilder<AuthAuditEvent, AuthAuditEventBuilder>() {
  override var self: AuthAuditEvent = AuthAuditEvent()
}
