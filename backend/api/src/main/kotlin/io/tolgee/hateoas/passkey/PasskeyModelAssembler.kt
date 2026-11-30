package io.tolgee.hateoas.passkey

import io.tolgee.api.v2.controllers.UserPasskeyController
import io.tolgee.model.passkey.UserPasskey
import org.springframework.hateoas.server.mvc.RepresentationModelAssemblerSupport
import org.springframework.stereotype.Component

@Component
class PasskeyModelAssembler :
  RepresentationModelAssemblerSupport<UserPasskey, PasskeyModel>(
    UserPasskeyController::class.java,
    PasskeyModel::class.java,
  ) {
  override fun toModel(entity: UserPasskey): PasskeyModel =
    PasskeyModel(
      id = entity.id,
      name = entity.name,
      createdAt = entity.createdAt,
      lastUsedAt = entity.lastUsedAt,
      backedUp = entity.backupState,
    )
}
