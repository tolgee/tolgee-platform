package io.tolgee.api.v2.controllers

import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import io.tolgee.dtos.security.passkey.PasskeyAuthenticationOptionsModel
import io.tolgee.dtos.security.passkey.PasskeyRegistrationOptionsModel
import io.tolgee.dtos.security.passkey.PasskeyRegistrationRequestDto
import io.tolgee.dtos.security.passkey.PasskeyRenameRequestDto
import io.tolgee.hateoas.passkey.PasskeyModel
import io.tolgee.hateoas.passkey.PasskeyModelAssembler
import io.tolgee.security.authentication.AuthenticationFacade
import io.tolgee.security.authentication.BypassEmailVerification
import io.tolgee.security.authentication.BypassForcedSsoAuthentication
import io.tolgee.security.authentication.RequiresSuperAuthentication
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
  private val passkeyModelAssembler: PasskeyModelAssembler,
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
  fun getPasskeyRegistrationOptions(): PasskeyRegistrationOptionsModel =
    passkeyService.createRegistrationOptions(authenticationFacade.authenticatedUserEntity)

  @PostMapping("")
  @Operation(
    summary = "Register passkey",
    description = "Stores a passkey created by the browser. The passkey can then be used to sign in.",
  )
  @RequiresSuperAuthentication
  fun registerPasskey(
    @RequestBody @Valid
    dto: PasskeyRegistrationRequestDto,
  ): PasskeyModel =
    passkeyModelAssembler.toModel(passkeyService.register(authenticationFacade.authenticatedUserEntity, dto))

  @PutMapping("/{id}")
  @Operation(summary = "Rename passkey")
  fun renamePasskey(
    @PathVariable id: Long,
    @RequestBody @Valid
    dto: PasskeyRenameRequestDto,
  ): PasskeyModel =
    passkeyModelAssembler.toModel(passkeyService.rename(authenticationFacade.authenticatedUserEntity, id, dto.name))

  @DeleteMapping("/{id}")
  @Operation(summary = "Delete passkey")
  @RequiresSuperAuthentication
  fun deletePasskey(
    @PathVariable id: Long,
  ) {
    passkeyService.delete(authenticationFacade.authenticatedUserEntity, id)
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
  fun getPasskeyAuthenticationOptions(): PasskeyAuthenticationOptionsModel =
    passkeyService.createAuthenticationOptions(authenticationFacade.authenticatedUserEntity)
}
