/*
 * Copyright (c) 2020. Tolgee
 */

package io.tolgee.service

import io.tolgee.component.CurrentDateProvider
import io.tolgee.component.email.EmailVerificationSender
import io.tolgee.configuration.tolgee.TolgeeProperties
import io.tolgee.constants.Message
import io.tolgee.dtos.cacheable.UserAccountDto
import io.tolgee.events.user.OnUserEmailVerifiedFirst
import io.tolgee.events.user.OnUserUpdated
import io.tolgee.exceptions.AuthenticationException
import io.tolgee.exceptions.BadRequestException
import io.tolgee.exceptions.NotFoundException
import io.tolgee.model.EmailVerification
import io.tolgee.model.UserAccount
import io.tolgee.repository.EmailVerificationRepository
import io.tolgee.security.ratelimit.RateLimitService
import io.tolgee.service.security.UserAccountService
import io.tolgee.util.addDays
import jakarta.servlet.http.HttpServletRequest
import org.apache.commons.lang3.RandomStringUtils
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.context.ApplicationEventPublisher
import org.springframework.context.annotation.Lazy
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class EmailVerificationService(
  private val tolgeeProperties: TolgeeProperties,
  private val emailVerificationRepository: EmailVerificationRepository,
  private val applicationEventPublisher: ApplicationEventPublisher,
  private val emailVerificationSender: EmailVerificationSender,
  private val rateLimitService: RateLimitService,
  private val currentDateProvider: CurrentDateProvider,
) {
  @Lazy
  @Autowired
  lateinit var userAccountService: UserAccountService

  @Transactional
  fun createForUser(
    userAccount: UserAccount,
    callbackUrl: String? = null,
    newEmail: String? = null,
  ): EmailVerification? {
    if (tolgeeProperties.authentication.needsEmailVerification) {
      val resultCallbackUrl = getCallbackUrl(callbackUrl)
      val code = generateCode()

      val isEmailChangeOfVerifiedAccount = userAccount.emailVerification == null && newEmail != null
      val emailVerification =
        userAccount.emailVerification?.also {
          it.newEmail = newEmail
          it.code = code
        } ?: EmailVerification(userAccount = userAccount, code = code, newEmail = newEmail).also {
          it.verifiedBeforeEmailChange = isEmailChangeOfVerifiedAccount
        }

      emailVerificationRepository.save(emailVerification)
      userAccount.emailVerification = emailVerification
      userAccountService.saveAndFlush(userAccount)

      if (newEmail != null) {
        emailVerificationSender.sendEmailVerification(userAccount, newEmail, resultCallbackUrl, code, false)
      } else {
        emailVerificationSender.sendEmailVerification(userAccount, userAccount.username, resultCallbackUrl, code)
      }
      return emailVerification
    }
    return null
  }

  @Transactional
  fun resendEmailVerification(
    userAccount: UserAccount,
    request: HttpServletRequest,
    callbackUrl: String? = null,
    newEmail: String? = null,
  ) {
    if (newEmail == null && isVerified(userAccount)) {
      throw BadRequestException(Message.EMAIL_ALREADY_VERIFIED)
    }

    val effectiveNewEmail = newEmail ?: userAccount.emailVerification?.newEmail
    val email = effectiveNewEmail ?: userAccount.username
    val policy = rateLimitService.getEmailVerificationIpRateLimitPolicy(request, email)

    if (policy != null) {
      rateLimitService.consumeBucket(policy)
    }
    createForUser(userAccount, callbackUrl, effectiveNewEmail)
  }

  @Transactional
  fun cancelEmailChange(
    userAccount: UserAccount,
    request: HttpServletRequest,
    callbackUrl: String? = null,
  ) {
    val emailChange = userAccount.emailVerification?.takeIf { it.newEmail != null } ?: return
    if (tolgeeProperties.authentication.needsEmailVerification && !emailChange.verifiedBeforeEmailChange) {
      restartSignUpVerification(userAccount, emailChange, request, callbackUrl)
      return
    }
    remove(emailChange, userAccount)
  }

  private fun restartSignUpVerification(
    userAccount: UserAccount,
    emailChange: EmailVerification,
    request: HttpServletRequest,
    callbackUrl: String?,
  ) {
    emailChange.newEmail = null
    resendEmailVerification(userAccount, request, callbackUrl)
  }

  fun getEmail(userAccount: UserAccount): String {
    return userAccount.emailVerification?.newEmail ?: userAccount.username
  }

  fun isVerified(userAccount: UserAccountDto): Boolean {
    return !tolgeeProperties.authentication.needsEmailVerification || userAccount.emailVerified
  }

  fun isVerified(userAccount: UserAccount): Boolean {
    return !(
      tolgeeProperties.authentication.needsEmailVerification &&
        userAccount.emailVerification != null
    )
  }

  fun check(userAccount: UserAccount) {
    if (!isVerified(userAccount)) {
      throw AuthenticationException(Message.EMAIL_NOT_VERIFIED)
    }
  }

  @Transactional
  fun verify(
    userId: Long,
    code: String,
  ) {
    val user = userAccountService.findActive(userId) ?: throw NotFoundException()
    val old = UserAccountDto.fromEntity(user)
    val emailVerification = user.emailVerification ?: throw BadRequestException(Message.EMAIL_ALREADY_VERIFIED)

    if (emailVerification.code != code || isExpired(emailVerification)) {
      throw BadRequestException(Message.EMAIL_VERIFICATION_CODE_NOT_VALID)
    }

    val newEmail = emailVerification.newEmail
    setNewEmailIfChanged(newEmail, user)

    remove(emailVerification, user)

    val isFirstEmailVerification = newEmail == null
    val isEmailChange = newEmail != null

    if (isFirstEmailVerification) {
      applicationEventPublisher.publishEvent(OnUserEmailVerifiedFirst(this, user))
    }

    if (isEmailChange) {
      applicationEventPublisher.publishEvent(OnUserUpdated(this, old, UserAccountDto.fromEntity(user)))
    }
  }

  private fun remove(
    emailVerification: EmailVerification,
    user: UserAccount,
  ) {
    user.emailVerification = null
    emailVerificationRepository.delete(emailVerification)
    userAccountService.saveAndFlush(user)
  }

  private fun isExpired(emailVerification: EmailVerification): Boolean {
    val issuedAt = emailVerification.updatedAt ?: return true
    return issuedAt.addDays(CODE_LIFETIME_DAYS) < currentDateProvider.date
  }

  private fun setNewEmailIfChanged(
    newEmail: String?,
    user: UserAccount,
  ) {
    newEmail?.let {
      user.username = it.lowercase()
    }
  }

  private fun generateCode(): String = RandomStringUtils.secure().nextAlphanumeric(50)

  private fun getCallbackUrl(callbackUrl: String?): String {
    var resultCallbackUrl = tolgeeProperties.frontEndUrl ?: callbackUrl

    if (resultCallbackUrl == null) {
      throw BadRequestException(Message.MISSING_CALLBACK_URL)
    }

    resultCallbackUrl += "/login/verify_email"
    return resultCallbackUrl
  }

  companion object {
    private const val CODE_LIFETIME_DAYS = 7
  }
}
