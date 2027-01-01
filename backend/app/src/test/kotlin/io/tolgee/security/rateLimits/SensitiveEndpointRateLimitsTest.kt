package io.tolgee.security.rateLimits

import io.micrometer.core.instrument.simple.SimpleMeterRegistry
import io.tolgee.ExceptionHandlers
import io.tolgee.Metrics
import io.tolgee.api.v2.controllers.ApiKeyController
import io.tolgee.api.v2.controllers.PatController
import io.tolgee.api.v2.controllers.UserMfaController
import io.tolgee.api.v2.controllers.V2InvitationController
import io.tolgee.api.v2.controllers.V2UserController
import io.tolgee.controllers.PublicController
import io.tolgee.controllers.resetPassword.PasswordResetController
import io.tolgee.security.ratelimit.RateLimited
import io.tolgee.security.ratelimit.RateLimitedException
import io.tolgee.testing.assert
import org.junit.jupiter.api.Test
import org.mockito.kotlin.mock
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.PostMapping
import kotlin.reflect.KClass

class SensitiveEndpointRateLimitsTest {
  private val hour = 3_600_000L
  private val minute = 60_000L

  @Test
  fun `credential endpoints of a signed-in user are limited per hour`() {
    listOf("enableMfa", "disableMfa", "regenerateRecoveryCodes").forEach {
      limitOf(UserMfaController::class, it).assertIs(10, hour, "mfa", authentication = true)
    }
    limitOf(V2UserController::class, "updateUserPassword").assertIs(5, hour, authentication = true)
    limitOf(V2UserController::class, "getSuperToken").assertIs(10, hour, authentication = true)
  }

  @Test
  fun `token creation is limited per hour and user, whichever token it is`() {
    listOf("create", "regenerate").forEach {
      limitOf(PatController::class, it).assertIs(30, hour, "pat-create", userWide = true)
      limitOf(ApiKeyController::class, it).assertIs(30, hour, "api-key-create", userWide = true)
    }
  }

  @Test
  fun `invitations are limited per hour and user, across projects and organizations`() {
    val limits = limitsOf(V2InvitationController::class, "inviteUser")
    limits.assert.hasSize(2)
    limits.forEach { it.assertIs(100, hour, "invite", userWide = true) }
  }

  @Test
  fun `public sign-in and sign-up endpoints are limited per minute or hour`() {
    limitOf(PublicController::class, "authenticateUser", post = true).assertIs(30, minute, authentication = true)
    limitOf(PublicController::class, "signUp").assertIs(30, hour, authentication = true)
    limitOf(PublicController::class, "validateEmail").assertIs(20, minute, authentication = true)
    limitOf(PublicController::class, "verifyEmail").assertIs(10, hour, authentication = true, userWide = true)
  }

  @Test
  fun `guessing a password reset code is limited across both endpoints that check it`() {
    listOf("resetPasswordValidate", "resetPasswordSet").forEach {
      limitOf(PasswordResetController::class, it)
        .assertIs(10, hour, "password-reset-code", authentication = true, userWide = true)
    }
  }

  @Test
  fun `a rate limited response tells the client when to retry`() {
    val response =
      ExceptionHandlers(Metrics(SimpleMeterRegistry()), mock()).handleRateLimited(
        RateLimitedException(retryAfter = 1_200, global = false),
      )

    response.statusCode.assert.isEqualTo(HttpStatus.TOO_MANY_REQUESTS)
    response.headers
      .getFirst(HttpHeaders.RETRY_AFTER)
      .assert
      .isEqualTo("2")
    response.body!!
      .retryAfter.assert
      .isEqualTo(1_200)
  }

  private fun limitsOf(
    controller: KClass<*>,
    method: String,
  ): List<RateLimited?> =
    controller.java.methods
      .filter { it.name == method }
      .map { it.getAnnotation(RateLimited::class.java) }

  private fun limitOf(
    controller: KClass<*>,
    method: String,
    post: Boolean? = null,
  ): RateLimited? =
    controller.java.methods
      .single { it.name == method && (post == null || it.isAnnotationPresent(PostMapping::class.java) == post) }
      .getAnnotation(RateLimited::class.java)

  private fun RateLimited?.assertIs(
    limit: Int,
    window: Long,
    bucket: String = "",
    authentication: Boolean = false,
    userWide: Boolean = false,
  ) {
    this.assert.isNotNull
    this!!
    listOf<Any>(this.limit, refillDurationInMs, bucketName, isAuthentication)
      .assert
      .isEqualTo(listOf<Any>(limit, window, bucket, authentication))
    if (userWide) pathVariablesToDiscriminate.assert.isEqualTo(0)
  }
}
