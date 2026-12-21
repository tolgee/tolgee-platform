package io.tolgee.security.authorization

import io.tolgee.model.enums.Scope

/**
 * Requires the caller to hold ALL of the given organization-level scopes on the request's
 * organization, enforced by `OrganizationAuthorizationInterceptor`.
 */
@Target(AnnotationTarget.FUNCTION, AnnotationTarget.ANNOTATION_CLASS)
annotation class RequiresOrganizationScopes(
  val scopes: Array<Scope>,
)

fun RequiresOrganizationScopes.scopesOrThrow(declaredOn: String): Array<Scope> {
  check(scopes.isNotEmpty() && scopes.all { it.organizationLevel }) {
    "`@RequiresOrganizationScopes` needs at least one scope and only organization-level ones on $declaredOn"
  }
  return scopes
}
