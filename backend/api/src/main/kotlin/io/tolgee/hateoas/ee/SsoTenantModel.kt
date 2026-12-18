package io.tolgee.hateoas.ee

import org.springframework.hateoas.RepresentationModel
import org.springframework.hateoas.server.core.Relation
import java.io.Serializable

@Suppress("unused")
@Relation(collectionRelation = "ssoTenants", itemRelation = "ssoTenant")
class SsoTenantModel(
  val enabled: Boolean,
  val authorizationUri: String,
  val clientId: String,
  val clientSecretSet: Boolean,
  val tokenUri: String,
  /**
   * When true, users with an email matching the organization's domain must sign in using SSO
   */
  val force: Boolean,
  val domain: String,
) : RepresentationModel<SsoTenantModel>(),
  Serializable
