package io.tolgee.controllers

import io.swagger.v3.oas.annotations.Operation
import io.tolgee.configuration.tolgee.TolgeeProperties
import io.tolgee.constants.Message
import io.tolgee.dtos.request.auth.SignUpDto
import io.tolgee.dtos.security.LoginRequest
import io.tolgee.exceptions.AuthenticationException
import io.tolgee.exceptions.BadRequestException
import io.tolgee.exceptions.DisabledFunctionalityException
import io.tolgee.hateoas.invitation.PublicInvitationModel
import io.tolgee.hateoas.invitation.PublicInvitationModelAssembler
import io.tolgee.model.enums.AuthAuditEventType
import io.tolgee.model.enums.UserSessionType
import io.tolgee.openApiDocs.OpenApiHideFromPublicDocs
import io.tolgee.security.authentication.AuthenticationFacade
import io.tolgee.security.authentication.JwtService
import io.tolgee.security.payload.JwtAuthenticationResponse
import io.tolgee.security.ratelimit.RateLimited
import io.tolgee.service.EmailVerificationService
import io.tolgee.service.invitation.InvitationService
import io.tolgee.service.security.AuthAuditService
import io.tolgee.service.security.MfaService
import io.tolgee.service.security.ReCaptchaValidationService
import io.tolgee.service.security.SignUpService
import io.tolgee.service.security.UserAccountService
import io.tolgee.service.security.UserCredentialsService
import io.tolgee.service.security.thirdParty.ThirdPartyAuthenticationService
import jakarta.validation.Valid
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.NotNull
import org.springframework.http.MediaType
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.bind.annotation.CrossOrigin
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import tools.jackson.databind.node.StringNode

@RestController
@CrossOrigin(origins = ["*"])
@RequestMapping("/api/public")
@AuthenticationTag
class PublicController(
  private val jwtService: JwtService,
  private val userAccountService: UserAccountService,
  private val emailVerificationService: EmailVerificationService,
  private val reCaptchaValidationService: ReCaptchaValidationService,
  private val signUpService: SignUpService,
  private val mfaService: MfaService,
  private val userCredentialsService: UserCredentialsService,
  private val tolgeeProperties: TolgeeProperties,
  private val thirdPartyAuthenticationService: ThirdPartyAuthenticationService,
  private val publicInvitationModelAssembler: PublicInvitationModelAssembler,
  private val invitationService: InvitationService,
  private val authenticationFacade: AuthenticationFacade,
  private val authAuditService: AuthAuditService,
) {
  private val authProperties get() = tolgeeProperties.authentication

  @Operation(summary = "Generate JWT token")
  @PostMapping("/generatetoken")
  @RateLimited(limit = 30, refillDurationInMs = 60_000, isAuthentication = true)
  fun authenticateUser(
    @RequestBody @Valid
    loginRequest: LoginRequest,
  ): JwtAuthenticationResponse {
    if (!authProperties.nativeEnabled) {
      throw AuthenticationException(Message.NATIVE_AUTHENTICATION_DISABLED)
    }

    val userAccount =
      try {
        val account = userCredentialsService.checkUserCredentials(loginRequest.username, loginRequest.password)
        mfaService.checkMfa(account, loginRequest.otp)
        account
      } catch (e: AuthenticationException) {
        recordFailedLogin(loginRequest.username, e)
        throw e
      }

    // two factor passed, so we can generate super token
    val jwt = jwtService.emitToken(userAccount.id, type = UserSessionType.LOGIN_NATIVE, isSuper = true)
    return JwtAuthenticationResponse(jwt)
  }

  private fun recordFailedLogin(
    username: String,
    exception: AuthenticationException,
  ) {
    // Every successful MFA login fails its first leg with MFA_ENABLED - the client only learns to
    // ask for the OTP from that error - so recording it would mark each of them as a failed login.
    if (exception.tolgeeMessage == Message.MFA_ENABLED) return

    authAuditService.recordIndependently(
      type = failedLoginType(exception.tolgeeMessage),
      userAccountId = userAccountService.findActiveOrDisabled(username)?.id,
      attemptedUsername = username,
      data = mutableMapOf("reason" to exception.tolgeeMessage?.name),
    )
  }

  private fun failedLoginType(message: Message?): AuthAuditEventType {
    if (message == Message.INVALID_OTP_CODE) return AuthAuditEventType.LOGIN_FAILED_INVALID_OTP
    return AuthAuditEventType.LOGIN_FAILED_BAD_CREDENTIALS
  }

  @PostMapping("/sign_up")
  @Transactional
  @OpenApiHideFromPublicDocs
  @Operation(
    summary = "Create new user account (Sign Up)",
    description = "When E-mail verification is enabled, null is returned. Otherwise JWT token is provided.",
  )
  @RateLimited(limit = 30, refillDurationInMs = 3_600_000, isAuthentication = true)
  fun signUp(
    @RequestBody @Valid
    dto: SignUpDto,
  ): JwtAuthenticationResponse? {
    if (!reCaptchaValidationService.validate(dto.recaptchaToken, "")) {
      throw BadRequestException(Message.INVALID_RECAPTCHA_TOKEN)
    }
    if (!authProperties.nativeEnabled) {
      throw DisabledFunctionalityException(Message.NATIVE_AUTHENTICATION_DISABLED)
    }
    return signUpService.signUp(dto)
  }

  @GetMapping("/verify_email/{userId}/{code}")
  @Operation(
    summary = "Set user account as verified",
    description = "It checks whether the code from email is valid",
  )
  @OpenApiHideFromPublicDocs
  @RateLimited(limit = 10, refillDurationInMs = 3_600_000, pathVariablesToDiscriminate = 0, isAuthentication = true)
  fun verifyEmail(
    @PathVariable("userId") @NotNull userId: Long,
    @PathVariable("code") @NotBlank code: String,
  ): JwtAuthenticationResponse {
    emailVerificationService.verify(userId, code)
    return JwtAuthenticationResponse(jwtService.emitToken(userId, type = UserSessionType.EMAIL_VERIFICATION))
  }

  @PostMapping(value = ["/validate_email"], consumes = [MediaType.APPLICATION_JSON_VALUE])
  @Operation(summary = "Validate if email is not in use")
  @OpenApiHideFromPublicDocs
  @RateLimited(limit = 20, refillDurationInMs = 60_000, isAuthentication = true)
  fun validateEmail(
    @RequestBody email: StringNode,
  ): Boolean {
    return userAccountService.findActive(email.asString()) == null
  }

  @GetMapping("/authorize_oauth/{serviceType}")
  @Operation(
    summary = "Authenticate user (third-part, oAuth)",
    description = "Authenticates user using third party oAuth service",
  )
  @Transactional
  fun authenticateUser(
    @PathVariable("serviceType") serviceType: String?,
    @RequestParam(value = "code", required = true) code: String?,
    @RequestParam(value = "redirect_uri", required = true) redirectUri: String?,
    @RequestParam(value = "invitationCode", required = false) invitationCode: String?,
    @RequestParam(value = "domain", required = false) domain: String?,
  ): JwtAuthenticationResponse {
    return thirdPartyAuthenticationService.authenticate(
      serviceType = serviceType,
      code = code,
      redirectUri = redirectUri,
      invitationCode = invitationCode,
      domain = domain,
    )
  }

  @GetMapping("/invitation_info/{code}")
  @Operation(summary = "Info about invitation")
  fun invitationInfo(
    @PathVariable("code") code: String?,
  ): PublicInvitationModel {
    val invitation = invitationService.getInvitation(code)
    return publicInvitationModelAssembler.toModel(invitation)
  }
}
