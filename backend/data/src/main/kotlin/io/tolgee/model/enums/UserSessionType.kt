package io.tolgee.model.enums

enum class UserSessionType {
  LOGIN_NATIVE,
  LOGIN_GITHUB,
  LOGIN_GOOGLE,
  LOGIN_OAUTH2,
  LOGIN_SSO,
  LOGIN_PASSKEY,
  SIGN_UP,
  EMAIL_VERIFICATION,
  IMPERSONATION,
  TEST,

  /**
   * Placeholder a refresh passes: the stored session keeps the type it was created with.
   */
  UNKNOWN,
}
