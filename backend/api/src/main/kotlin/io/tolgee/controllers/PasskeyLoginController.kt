package io.tolgee.controllers

import io.swagger.v3.oas.annotations.Operation
import io.tolgee.configuration.tolgee.TolgeeProperties
import io.tolgee.constants.Message
import io.tolgee.dtos.security.passkey.PasskeyAssertionDto
import io.tolgee.dtos.security.passkey.PasskeyAuthenticationOptionsModel
import io.tolgee.exceptions.AuthenticationException
import io.tolgee.security.authentication.JwtService
import io.tolgee.security.payload.JwtAuthenticationResponse
import io.tolgee.security.ratelimit.RateLimited
import io.tolgee.service.security.UserCredentialsService
import io.tolgee.service.security.passkey.PasskeyAuthenticationService
import jakarta.validation.Valid
import org.springframework.web.bind.annotation.CrossOrigin
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@RestController
@CrossOrigin(origins = ["*"])
@RequestMapping("/api/public/passkey")
@AuthenticationTag
class PasskeyLoginController(
  private val tolgeeProperties: TolgeeProperties,
  private val passkeyAuthenticationService: PasskeyAuthenticationService,
  private val userCredentialsService: UserCredentialsService,
  private val jwtService: JwtService,
) {
  @Operation(
    summary = "Get passkey sign-in options",
    description =
      "Returns WebAuthn options for navigator.credentials.get() without allowed credentials, " +
        "so the browser offers the user's discoverable passkeys. Send the assertion to /api/public/passkey/login.",
  )
  @PostMapping("/authentication-options")
  @RateLimited(5, isAuthentication = true)
  fun getPasskeyLoginOptions(): PasskeyAuthenticationOptionsModel {
    checkNativeAuthenticationEnabled()
    return passkeyAuthenticationService.createLoginOptions()
  }

  @Operation(summary = "Sign in with a passkey", description = "Verifies the passkey assertion and returns a super JWT")
  @PostMapping("/login")
  @RateLimited(5, isAuthentication = true)
  fun loginWithPasskey(
    @RequestBody @Valid
    assertion: PasskeyAssertionDto,
  ): JwtAuthenticationResponse {
    checkNativeAuthenticationEnabled()
    val userAccount = passkeyAuthenticationService.verifyLoginAssertion(assertion)
    userCredentialsService.checkCanSignInWithoutPassword(userAccount)
    return JwtAuthenticationResponse(jwtService.emitToken(userAccount.id, isSuper = true))
  }

  private fun checkNativeAuthenticationEnabled() {
    if (!tolgeeProperties.authentication.nativeEnabled) {
      throw AuthenticationException(Message.NATIVE_AUTHENTICATION_DISABLED)
    }
  }
}
