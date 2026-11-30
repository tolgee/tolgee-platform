package io.tolgee.api.v2.controllers

import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import io.tolgee.dtos.security.passkey.PasskeyAuthenticationOptionsModel
import io.tolgee.dtos.security.passkey.PasskeyRegistrationOptionsModel
import io.tolgee.dtos.security.passkey.PasskeyRegistrationRequestDto
import io.tolgee.dtos.security.passkey.PasskeyRenameRequestDto
import io.tolgee.hateoas.passkey.PasskeyModel
import io.tolgee.hateoas.passkey.PasskeyModelAssembler
import io.tolgee.hateoas.passkey.PasskeyRegistrationResultModel
import io.tolgee.security.authentication.AuthenticationFacade
import io.tolgee.security.authentication.BypassEmailVerification
import io.tolgee.security.authentication.BypassForcedSsoAuthentication
import io.tolgee.security.authentication.JwtService
import io.tolgee.security.authentication.RequiresSuperAuthentication
import io.tolgee.security.payload.JwtAuthenticationResponse
import io.tolgee.service.security.MfaTransition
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
@Tag(name = "User Multi-Factor Authentication")
class UserPasskeyController(
  private val authenticationFacade: AuthenticationFacade,
  private val passkeyService: PasskeyService,
  private val passkeyModelAssembler: PasskeyModelAssembler,
  private val jwtService: JwtService,
) {
  @GetMapping("")
  @Operation(summary = "List passkeys", description = "Returns passkeys of the current user")
  fun listPasskeys(): CollectionModel<PasskeyModel> =
    passkeyModelAssembler.toCollectionModel(passkeyService.findAll(authenticationFacade.authenticatedUserEntity))

  @PostMapping("/registration-options")
  @Operation(
    summary = "Get passkey registration options",
    description = "Returns WebAuthn options for navigator.credentials.create() and a single-use challenge id",
  )
  @RequiresSuperAuthentication
  fun getPasskeyRegistrationOptions(): PasskeyRegistrationOptionsModel =
    passkeyService.createRegistrationOptions(authenticationFacade.authenticatedUserEntity)

  @PostMapping("")
  @Operation(
    summary = "Register passkey",
    description =
      "Stores a passkey created by the browser. When it is the first multi-factor authentication method, " +
        "invalidates all previous sessions and returns recovery codes.",
  )
  @RequiresSuperAuthentication
  fun registerPasskey(
    @RequestBody @Valid
    dto: PasskeyRegistrationRequestDto,
  ): PasskeyRegistrationResultModel {
    val result = passkeyService.register(authenticationFacade.authenticatedUserEntity, dto)
    return PasskeyRegistrationResultModel(
      passkey = passkeyModelAssembler.toModel(result.passkey),
      recoveryCodes = (result.mfaTransition as? MfaTransition.TurnedOn)?.recoveryCodes,
      accessToken = jwtService.emitTokenRefreshForCurrentUser(isSuper = true),
    )
  }

  @PutMapping("/{id}")
  @Operation(summary = "Rename passkey")
  fun renamePasskey(
    @PathVariable id: Long,
    @RequestBody @Valid
    dto: PasskeyRenameRequestDto,
  ): PasskeyModel =
    passkeyModelAssembler.toModel(passkeyService.rename(authenticationFacade.authenticatedUserEntity, id, dto.name))

  @DeleteMapping("/{id}")
  @Operation(
    summary = "Delete passkey",
    description =
      "Deletes the passkey. When it was the last multi-factor authentication method, " +
        "invalidates all previous sessions and deletes the recovery codes.",
  )
  @RequiresSuperAuthentication
  fun deletePasskey(
    @PathVariable id: Long,
  ): JwtAuthenticationResponse {
    passkeyService.delete(authenticationFacade.authenticatedUserEntity, id)
    return JwtAuthenticationResponse(jwtService.emitTokenRefreshForCurrentUser(isSuper = true))
  }

  @PostMapping("/authentication-options")
  @Operation(
    summary = "Get passkey authentication options",
    description =
      "Returns WebAuthn options for navigator.credentials.get(). " +
        "Send the assertion as `passkey` to /v2/user/generate-super-token.",
  )
  @BypassEmailVerification
  @BypassForcedSsoAuthentication
  fun getPasskeyAuthenticationOptions(): PasskeyAuthenticationOptionsModel =
    passkeyService.createAuthenticationOptions(authenticationFacade.authenticatedUserEntity)
}
