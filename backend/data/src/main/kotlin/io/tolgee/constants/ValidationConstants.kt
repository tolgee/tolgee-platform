package io.tolgee.constants

object ValidationConstants {
  const val MAX_TAG_LENGTH = 100
  const val MAX_NAMESPACE_LENGTH = 100
  const val MAX_ORGANIZATION_NAME_LENGTH = 50

  /** EmailService does not send to other addresses. */
  const val ASCII_EMAIL_REGEX = "\\p{Print}*"
}
