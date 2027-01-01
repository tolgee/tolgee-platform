package io.tolgee.controllers.resetPassword

import io.swagger.v3.oas.annotations.Operation
import io.tolgee.configuration.tolgee.TolgeeProperties
import io.tolgee.constants.Message
import io.tolgee.controllers.AuthenticationTag
import io.tolgee.dtos.request.auth.ResetPassword
import io.tolgee.dtos.request.auth.ResetPasswordRequest
import io.tolgee.exceptions.AuthenticationException
import io.tolgee.exceptions.BadRequestException
import io.tolgee.exceptions.DisabledFunctionalityException
import io.tolgee.model.UserAccount
import io.tolgee.model.enums.AllTokensInvalidatedTrigger
import io.tolgee.openApiDocs.OpenApiHideFromPublicDocs
import io.tolgee.security.ratelimit.RateLimited
import io.tolgee.service.security.UserAccountService
import jakarta.validation.Valid
import org.springframework.context.ApplicationContext
import org.springframework.web.bind.annotation.CrossOrigin
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@RestController
@CrossOrigin(origins = ["*"])
@RequestMapping("/api/public")
@AuthenticationTag
class PasswordResetController(
  private val userAccountService: UserAccountService,
  private val applicationContext: ApplicationContext,
  private val tolgeeProperties: TolgeeProperties,
) {
  private val authProperties get() = tolgeeProperties.authentication

  @Operation(summary = "Request password reset")
  @PostMapping("/reset_password_request")
  @OpenApiHideFromPublicDocs
  @RateLimited(limit = 2, refillDurationInMs = 300000)
  fun resetPasswordRequest(
    @RequestBody @Valid
    request: ResetPasswordRequest,
  ) {
    ResetPasswordRequestHandler(applicationContext, request).handle()
  }

  @GetMapping("/reset_password_validate/{email}/{code}")
  @Operation(summary = "Validate password-resetting key")
  @OpenApiHideFromPublicDocs
  @RateLimited(
    limit = 10,
    refillDurationInMs = 3_600_000,
    bucketName = "password-reset-code",
    pathVariablesToDiscriminate = 0,
    isAuthentication = true,
  )
  fun resetPasswordValidate(
    @PathVariable("code") code: String,
    @PathVariable("email") email: String,
  ) {
    if (!authProperties.nativeEnabled) {
      throw DisabledFunctionalityException(Message.NATIVE_AUTHENTICATION_DISABLED)
    }
    validateEmailCode(code, email)
  }

  @PostMapping("/reset_password_set")
  @Operation(summary = "Set a new password", description = "Checks the password reset code from e-mail")
  @OpenApiHideFromPublicDocs
  @RateLimited(
    limit = 10,
    refillDurationInMs = 3_600_000,
    bucketName = "password-reset-code",
    pathVariablesToDiscriminate = 0,
    isAuthentication = true,
  )
  fun resetPasswordSet(
    @RequestBody @Valid
    request: ResetPassword,
  ) {
    if (!authProperties.nativeEnabled) {
      throw DisabledFunctionalityException(Message.NATIVE_AUTHENTICATION_DISABLED)
    }
    val userAccount = validateEmailCode(request.code!!, request.email!!)
    if (userAccount.accountType === UserAccount.AccountType.MANAGED) {
      throw AuthenticationException(Message.OPERATION_UNAVAILABLE_FOR_ACCOUNT_TYPE)
    }
    if (userAccount.accountType === UserAccount.AccountType.THIRD_PARTY) {
      userAccountService.setAccountType(userAccount, UserAccount.AccountType.LOCAL)
    }
    userAccountService.setUserPassword(userAccount, request.password, AllTokensInvalidatedTrigger.PASSWORD_RESET)
  }

  private fun validateEmailCode(
    code: String,
    email: String,
  ): UserAccount {
    val userAccount = userAccountService.findActive(email) ?: throw BadRequestException(Message.BAD_CREDENTIALS)
    if (!userAccountService.matchesResetCode(userAccount, code)) {
      throw BadRequestException(Message.BAD_CREDENTIALS)
    }
    if (userAccountService.isResetCodeExpired(userAccount)) {
      throw BadRequestException(Message.RESET_PASSWORD_CODE_EXPIRED)
    }
    return userAccount
  }
}
