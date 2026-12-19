package io.tolgee.formats.pdf

class PdfConversionException(
  val reason: Reason,
  message: String,
  cause: Throwable? = null,
) : RuntimeException(message, cause) {
  enum class Reason {
    INVALID_PDF,
    ENCRYPTED,
    NO_TEXT_LAYER,
    TOO_LARGE,
  }
}
