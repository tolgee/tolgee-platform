package io.tolgee.security

import jakarta.servlet.http.HttpServletRequest

class OriginalConnection(
  val peerAddress: String?,
  val forwardedFor: List<String>,
) {
  companion object {
    const val REQUEST_ATTRIBUTE = "io.tolgee.originalConnection"

    fun of(request: HttpServletRequest) =
      OriginalConnection(request.remoteAddr, request.getHeaders("X-Forwarded-For").toList())
  }
}
