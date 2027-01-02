package io.tolgee.api.v2.controllers

import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import io.tolgee.dtos.security.passkey.PasskeyAuthenticationOptionsModel
import io.tolgee.dtos.security.passkey.PasskeyPromptSkippedRequestDto
import io.tolgee.dtos.security.passkey.PasskeyRegistrationOptionsModel
import io.tolgee.dtos.security.passkey.PasskeyRegistrationOptionsRequestDto
import io.tolgee.dtos.security.passkey.PasskeyRegistrationRequestDto
import io.tolgee.dtos.security.passkey.PasskeyRenameRequestDto
import io.tolgee.exceptions.PermissionException
import io.tolgee.hateoas.passkey.PasskeyModel
import io.tolgee.hateoas.passkey.PasskeyModelAssembler
import io.tolgee.security.authentication.AuthenticationFacade
import io.tolgee.security.authentication.BypassEmailVerification
import io.tolgee.security.authentication.BypassForcedSsoAuthentication
import io.tolgee.security.authentication.RequiresSuperAuthentication
import io.tolgee.security.ratelimit.RateLimited
import io.tolgee.service.security.passkey.PasskeyAuthenticationService
import io.tolgee.service.security.passkey.PasskeyPromptService
import io.tolgee.service.security.passkey.PasskeyService
import jakarta.validation.Valid
import org.springframework.hateoas.CollectionModel
import org.springframework.web.bind.annotation.CrossOrigin
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@RestController
@CrossOrigin(origins = ["*"])
@RequestMapping("/v2/user/passkeys")
@Tag(name = "User Passkeys")
class UserPasskeyController(
  private val authenticationFacade: AuthenticationFacade,
  private val passkeyService: PasskeyService,
  private val passkeyAuthenticationService: PasskeyAuthenticationService,
  private val passkeyPromptService: PasskeyPromptService,
  private val passkeyModelAssembler: PasskeyModelAssembler,
) {
  @GetMapping("")
  @Operation(summary = "List passkeys", description = "Returns passkeys of the current user")
  fun listPasskeys(): CollectionModel<PasskeyModel> =
    passkeyModelAssembler.toCollectionModel(passkeyService.findAll(authenticationFacade.authenticatedUserEntity))

  @PostMapping("/registration-options")
  @Operation(
    summary = "Get passkey registration options",
    description =
      "Returns WebAuthn options for navigator.credentials.create() and a single-use challenge id. " +
        "The caller proves their identity with the current password, and with a TOTP code when TOTP is enabled. " +
        "An existing passkey is not accepted as a proof.",
  )
  @RateLimited(limit = 10, refillDurationInMs = 900_000, bucketName = "credentials", isAuthentication = true)
  fun getPasskeyRegistrationOptions(
    @RequestBody @Valid
    dto: PasskeyRegistrationOptionsRequestDto,
  ): PasskeyRegistrationOptionsModel {
    refuseWhenImpersonating()
    return passkeyService.createRegistrationOptions(authenticationFacade.authenticatedUserEntity, dto)
  }

  @PostMapping("")
  @Operation(
    summary = "Register passkey",
    description =
      "Stores a passkey created by the browser for a challenge from /v2/user/passkeys/registration-options. " +
        "The passkey can then be used to sign in.",
  )
  fun registerPasskey(
    @RequestBody @Valid
    dto: PasskeyRegistrationRequestDto,
  ): PasskeyModel {
    refuseWhenImpersonating()
    return passkeyModelAssembler.toModel(passkeyService.register(authenticationFacade.authenticatedUserEntity, dto))
  }

  @PutMapping("/{id}")
  @Operation(summary = "Rename passkey")
  fun renamePasskey(
    @PathVariable id: Long,
    @RequestBody @Valid
    dto: PasskeyRenameRequestDto,
  ): PasskeyModel {
    refuseWhenImpersonating()
    return passkeyModelAssembler.toModel(
      passkeyService.rename(authenticationFacade.authenticatedUserEntity, id, dto.name),
    )
  }

  @DeleteMapping("/{id}")
  @Operation(summary = "Delete passkey")
  @RequiresSuperAuthentication
  fun deletePasskey(
    @PathVariable id: Long,
  ) {
    refuseWhenImpersonating()
    passkeyService.delete(authenticationFacade.authenticatedUserEntity, id)
  }

  @PutMapping("/review-confirmed")
  @Operation(
    summary = "Confirm passkey review",
    description = "Confirms that the user has reviewed their passkeys after their password was changed or reset.",
  )
  fun confirmPasskeysReview() {
    refuseWhenImpersonating()
    passkeyService.confirmReview(authenticationFacade.authenticatedUserEntity)
  }

  @PutMapping("/prompt-skipped")
  @Operation(
    summary = "Skip passkey prompt",
    description =
      "Records that the user declined the offer to add a passkey. " +
        "The offer is made again on the same occasion 3 days after the first skip, " +
        "14 days after the second one and 90 days after each later one. " +
        "A call made while the offer is still skipped changes nothing.",
  )
  fun skipPasskeyPrompt(
    @RequestBody @Valid
    dto: PasskeyPromptSkippedRequestDto,
  ) {
    refuseWhenImpersonating()
    passkeyPromptService.skip(authenticationFacade.authenticatedUser.id, dto.trigger!!)
  }

  @PostMapping("/authentication-options")
  @Operation(
    summary = "Get passkey authentication options",
    description =
      "Returns WebAuthn options for confirming a sensitive operation with a passkey. " +
        "Send the assertion as `passkey` to /v2/user/generate-super-token.",
  )
  @BypassEmailVerification
  @BypassForcedSsoAuthentication
  @RateLimited(5, isAuthentication = true)
  fun getPasskeyAuthenticationOptions(): PasskeyAuthenticationOptionsModel {
    refuseWhenImpersonating()
    return passkeyAuthenticationService.createAuthenticationOptions(authenticationFacade.authenticatedUserEntity)
  }

  private fun refuseWhenImpersonating() {
    if (authenticationFacade.actingUser != null) {
      throw PermissionException()
    }
  }
}
