package io.tolgee.hateoas.oauth2

data class ConsentInfoModel(
  val appName: String,
  val scopes: List<String>,
  val requiredScopes: List<String>,
  val project: OAuth2ProjectModel?,
  // The client's authorize-time project hint, regardless of access; set with a null [project] = a project the user can't edit here.
  val requestedProjectId: Long?,
  val verified: Boolean,
  // The code goes to a port on the user's machine, which no client_id can prove the ownership of.
  val redirectsToLocalApp: Boolean,
  // The site an outside app's code goes to; null for a local app and for the clients Tolgee ships.
  val redirectHost: String?,
  val clientOrigin: String?,
)
