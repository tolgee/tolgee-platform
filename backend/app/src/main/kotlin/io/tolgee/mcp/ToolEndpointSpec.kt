package io.tolgee.mcp

import io.tolgee.activity.RequestActivity
import io.tolgee.activity.data.ActivityType
import io.tolgee.constants.Feature
import io.tolgee.model.enums.Scope
import io.tolgee.security.authentication.AllowApiAccess
import io.tolgee.security.authentication.AuthTokenType
import io.tolgee.security.authentication.ReadOnlyOperation
import io.tolgee.security.authentication.RequiresSuperAuthentication
import io.tolgee.security.authentication.WriteOperation
import io.tolgee.security.authorization.IsGlobalRoute
import io.tolgee.security.authorization.RequiresFeatures
import io.tolgee.security.authorization.RequiresOneOfFeatures
import io.tolgee.security.authorization.RequiresOrganizationScopes
import io.tolgee.security.authorization.RequiresProjectPermissions
import io.tolgee.security.authorization.UseDefaultPermissions
import io.tolgee.security.authorization.scopesOrThrow
import io.tolgee.security.oauth2.OAuth2Scopes
import io.tolgee.security.ratelimit.RateLimited
import org.springframework.core.annotation.AnnotatedElementUtils
import org.springframework.core.annotation.AnnotationUtils
import org.springframework.core.annotation.MergedAnnotations
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.PatchMapping
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestMapping
import kotlin.reflect.KFunction
import kotlin.reflect.jvm.javaMethod

data class RateLimitSpec(
  val limit: Int,
  val refillDurationInMs: Long,
)

data class ToolEndpointSpec(
  val mcpOperation: String,
  val requiredScopes: Array<Scope>?,
  val allowedTokenType: AuthTokenType,
  val isWriteOperation: Boolean,
  val useDefaultPermissions: Boolean = false,
  val isGlobalRoute: Boolean = false,
  val requiredOrgScopes: Array<Scope>? = null,
  val requiredFeatures: Array<out Feature>? = null,
  val requiredOneOfFeatures: Array<out Feature>? = null,
  val activityType: ActivityType? = null,
  val rateLimitPolicy: RateLimitSpec? = null,
  val allowsOAuthToken: Boolean = allowedTokenType == AuthTokenType.ANY,
  val isOrganizationRoute: Boolean = false,
  /**
   * On an organization route requiring no scopes, an OAuth token must hold one of these. Only the token: the
   * user's role need not, as the REST twin asks nothing of it. Empty refuses every OAuth token there.
   */
  val oauthAnyOfOrgScopes: Set<Scope> = emptySet(),
) {
  /** Must match the OAuth refusals in [McpRequestContext.checkTokenType] and [McpRequestContext.checkOrgScopes]. */
  val isAvailableToOAuth: Boolean
    get() =
      allowsOAuthToken &&
        (requiredOrgScopes == null || OAuth2Scopes.ORGANIZATION.containsAll(requiredOrgScopes.toList())) &&
        (!isOrganizationRoute || requiredOrgScopes != null || oauthAnyOfOrgScopes.isNotEmpty())
}

fun buildSpec(
  controllerMethod: KFunction<*>,
  mcpOperation: String,
): ToolEndpointSpec {
  val method =
    controllerMethod.javaMethod
      ?: error("MCP tool $mcpOperation: cannot resolve Java method from KFunction")
  return buildSpecFromMethod(method, mcpOperation)
}

fun buildSpec(
  controllerClass: Class<*>,
  methodName: String,
  mcpOperation: String,
  vararg paramTypes: Class<*>,
): ToolEndpointSpec {
  val method = controllerClass.getMethod(methodName, *paramTypes)
  return buildSpecFromMethod(method, mcpOperation)
}

private fun buildSpecFromMethod(
  method: java.lang.reflect.Method,
  mcpOperation: String,
): ToolEndpointSpec {
  checkAllAnnotationsHandled(method, mcpOperation)
  val allowApiAccess = AnnotationUtils.getAnnotation(method, AllowApiAccess::class.java)
  require(allowApiAccess != null) {
    "MCP tool $mcpOperation references ${method.name} which lacks @AllowApiAccess"
  }

  require(AnnotationUtils.getAnnotation(method, RequiresSuperAuthentication::class.java) == null) {
    "MCP tool $mcpOperation references ${method.name} which requires super authentication (not supported in MCP)"
  }

  val rateLimited = AnnotationUtils.getAnnotation(method, RateLimited::class.java)

  return ToolEndpointSpec(
    mcpOperation = mcpOperation,
    requiredScopes = AnnotationUtils.getAnnotation(method, RequiresProjectPermissions::class.java)?.scopes,
    useDefaultPermissions = AnnotationUtils.getAnnotation(method, UseDefaultPermissions::class.java) != null,
    isGlobalRoute = AnnotationUtils.getAnnotation(method, IsGlobalRoute::class.java) != null,
    requiredOrgScopes =
      AnnotationUtils
        .getAnnotation(
          method,
          RequiresOrganizationScopes::class.java,
        )?.scopesOrThrow("MCP tool $mcpOperation"),
    requiredFeatures = AnnotationUtils.getAnnotation(method, RequiresFeatures::class.java)?.features,
    requiredOneOfFeatures = AnnotationUtils.getAnnotation(method, RequiresOneOfFeatures::class.java)?.features,
    allowedTokenType = allowApiAccess.tokenType,
    activityType = AnnotationUtils.getAnnotation(method, RequestActivity::class.java)?.activity,
    rateLimitPolicy = rateLimited?.let { RateLimitSpec(it.limit, it.refillDurationInMs) },
    isOrganizationRoute =
      AnnotatedElementUtils
        .findMergedAnnotation(method.declaringClass, RequestMapping::class.java)
        ?.path
        ?.any { it.startsWith("/v2/organizations/{organizationId") } == true,
    isWriteOperation =
      when {
        AnnotationUtils.getAnnotation(method, WriteOperation::class.java) != null -> true
        AnnotationUtils.getAnnotation(method, ReadOnlyOperation::class.java) != null -> false
        else ->
          method.annotations.any {
            it is PostMapping || it is PutMapping || it is DeleteMapping || it is PatchMapping
          }
      },
  )
}

private val handledAnnotations =
  setOf(
    AllowApiAccess::class.java,
    RequiresSuperAuthentication::class.java,
    RequiresProjectPermissions::class.java,
    UseDefaultPermissions::class.java,
    IsGlobalRoute::class.java,
    RequiresOrganizationScopes::class.java,
    RequiresFeatures::class.java,
    RequiresOneOfFeatures::class.java,
    RequestActivity::class.java,
    RateLimited::class.java,
    WriteOperation::class.java,
    ReadOnlyOperation::class.java,
  )

private val guardedPackages = listOf("io.tolgee.security.", "io.tolgee.activity.")

private fun checkAllAnnotationsHandled(
  method: java.lang.reflect.Method,
  mcpOperation: String,
) {
  val unhandled =
    MergedAnnotations
      .from(method)
      .map { it.type }
      .filter { cls -> guardedPackages.any { cls.name.startsWith(it) } }
      .filterNot { it in handledAnnotations }
      .distinct()
  require(unhandled.isEmpty()) {
    "MCP tool $mcpOperation references ${method.name} annotated with " +
      "${unhandled.map { it.simpleName }}, which the MCP security mirror does not handle. " +
      "Mirror it in McpRequestContext and ToolEndpointSpec, or the MCP tool will skip " +
      "the check it enforces (GHSA-j998-54vh-rwpg)."
  }
}
