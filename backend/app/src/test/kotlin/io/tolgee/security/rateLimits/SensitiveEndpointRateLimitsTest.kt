package io.tolgee.security.rateLimits

import io.tolgee.api.v2.controllers.ApiKeyController
import io.tolgee.api.v2.controllers.PatController
import io.tolgee.api.v2.controllers.UserMfaController
import io.tolgee.api.v2.controllers.UserPasskeyController
import io.tolgee.api.v2.controllers.V2InvitationController
import io.tolgee.api.v2.controllers.V2UserController
import io.tolgee.controllers.PublicController
import io.tolgee.security.ratelimit.RateLimited
import io.tolgee.testing.assert
import org.junit.jupiter.api.Test
import org.springframework.web.bind.annotation.PostMapping
import kotlin.reflect.KClass

class SensitiveEndpointRateLimitsTest {
  private val quarterHour = 900_000L
  private val minute = 60_000L

  @Test
  fun `endpoints that check the password or second factor of a signed-in user are limited`() {
    listOf("enableMfa", "disableMfa", "regenerateRecoveryCodes").forEach {
      limitsOf(UserMfaController::class, it).assertAllAre(10, quarterHour, "mfa", authentication = true)
    }
    limitsOf(V2UserController::class, "updateUserPassword").assertAllAre(5, quarterHour, authentication = true)
    limitsOf(V2UserController::class, "getSuperToken").assertAllAre(10, quarterHour, authentication = true)
    listOf("updateUser", "updateUserOld").forEach {
      limitsOf(V2UserController::class, it).assertAllAre(10, quarterHour, "user-update", authentication = true)
    }
    limitsOf(UserPasskeyController::class, "getPasskeyRegistrationOptions")
      .assertAllAre(10, quarterHour, authentication = true)
  }

  @Test
  fun `creating and regenerating a token share one limit per token kind, whichever token is regenerated`() {
    listOf("create", "regenerate").forEach {
      limitsOf(PatController::class, it).assertAllAre(15, quarterHour, "pat-secret", pathVariables = 0)
      limitsOf(ApiKeyController::class, it).assertAllAre(15, quarterHour, "api-key-secret", pathVariables = 0)
    }
  }

  @Test
  fun `invitations share one limit across projects and organizations`() {
    val limits = limitsOf(V2InvitationController::class, "inviteUser")
    limits.assert.hasSize(2)
    limits.assertAllAre(50, quarterHour, "invite", pathVariables = 0)
  }

  @Test
  fun `public login and sign-up endpoints are limited per minute`() {
    limitsOf(PublicController::class, "authenticateUser")
      .filter { it.isAnnotationPresent(PostMapping::class.java) }
      .assertAllAre(30, minute, authentication = true)
    limitsOf(PublicController::class, "signUp").assertAllAre(10, minute, authentication = true)
    limitsOf(PublicController::class, "validateEmail").assertAllAre(20, minute, authentication = true)
  }

  private fun limitsOf(
    controller: KClass<*>,
    method: String,
  ) = controller.java.methods.filter { it.name == method }

  private fun List<java.lang.reflect.Method>.assertAllAre(
    limit: Int,
    window: Long,
    bucket: String = "",
    authentication: Boolean = false,
    pathVariables: Int = 1,
  ) {
    this.assert.isNotEmpty
    forEach { method ->
      val actual = method.getAnnotation(RateLimited::class.java)
      actual.assert.describedAs(method.name).isNotNull
      listOf<Any>(
        actual.limit,
        actual.refillDurationInMs,
        actual.bucketName,
        actual.isAuthentication,
        actual.pathVariablesToDiscriminate,
      ).assert.describedAs(method.name).isEqualTo(listOf<Any>(limit, window, bucket, authentication, pathVariables))
    }
  }
}
