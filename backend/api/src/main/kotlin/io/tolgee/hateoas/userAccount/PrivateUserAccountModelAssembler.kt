package io.tolgee.hateoas.userAccount

import io.tolgee.api.isMfaEnabled
import io.tolgee.api.v2.controllers.V2UserController
import io.tolgee.dtos.queryResults.UserAccountView
import io.tolgee.dtos.security.passkey.PasskeyPromptTrigger
import io.tolgee.hateoas.passkey.PasskeyPromptModel
import io.tolgee.model.UserAccount
import io.tolgee.service.AvatarService
import io.tolgee.service.security.passkey.PasskeyPromptService
import org.springframework.hateoas.server.mvc.RepresentationModelAssemblerSupport
import org.springframework.stereotype.Component

@Component
class PrivateUserAccountModelAssembler(
  private val avatarService: AvatarService,
  private val passkeyPromptService: PasskeyPromptService,
) : RepresentationModelAssemblerSupport<UserAccountView, PrivateUserAccountModel>(
    V2UserController::class.java,
    PrivateUserAccountModel::class.java,
  ) {
  override fun toModel(view: UserAccountView): PrivateUserAccountModel {
    val avatar = avatarService.getAvatarLinks(view.avatarHash)
    val duePasskeyPrompts = passkeyPromptService.findDuePrompts(view)

    return PrivateUserAccountModel(
      id = view.id,
      username = view.username,
      name = view.name,
      domain = view.domain,
      emailAwaitingVerification = view.emailAwaitingVerification,
      mfaEnabled = view.isMfaEnabled,
      hasPasskeys = view.hasPasskeys,
      passkeysReviewRequired = view.passkeysReviewRequired,
      passkeyPrompt =
        PasskeyPromptModel(
          signIn = PasskeyPromptTrigger.SIGN_IN in duePasskeyPrompts,
          stepUp = PasskeyPromptTrigger.STEP_UP in duePasskeyPrompts,
        ),
      avatar = avatar,
      accountType = view.accountType ?: UserAccount.AccountType.LOCAL,
      thirdPartyAuthType = view.thirdPartyAuthType,
      globalServerRole = view.role ?: UserAccount.Role.USER,
      deletable = view.isDeletable,
      needsSuperJwtToken = view.needsSuperJwt,
      profileVisibility = view.profileVisibility,
    )
  }
}
