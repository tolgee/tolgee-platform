package io.tolgee.util

import org.springframework.security.web.util.matcher.IpAddressMatcher

fun validateIpRanges(
  propertyName: String,
  ranges: List<String>,
) {
  ranges.forEach {
    try {
      require(!it.substringAfter('/', "").startsWith("-")) { "Negative prefix length" }
      IpAddressMatcher(it)
    } catch (e: IllegalArgumentException) {
      throw IllegalArgumentException("$propertyName contains an invalid IP address or CIDR range: \"$it\"", e)
    }
  }
}

fun isInAnyIpRange(
  ip: String,
  ranges: List<String>,
): Boolean =
  ranges.any {
    try {
      IpAddressMatcher(it).matches(ip)
    } catch (e: IllegalArgumentException) {
      false
    }
  }
