package io.tolgee.configuration.tolgee

import io.tolgee.configuration.annotations.DocProperty
import io.tolgee.util.validateIpRanges

@DocProperty(
  prefix = "tolgee.authentication.admin-access",
  displayName = "Admin access restriction",
  description =
    "Restricts the privileges of server administrators and supporters to selected networks, " +
      "for example your company VPN.\n\n" +
      "From any other address, the server administration is not available, accounts cannot be impersonated, " +
      "and administrators and supporters can only access what a regular user with the same memberships could. " +
      "The restriction applies to the UI as well as the API, including personal access tokens. " +
      "Slack commands never use these privileges when the restriction is on.\n\n" +
      "Refused requests to the server administration and refused impersonation are logged as warnings starting " +
      "with `Admin access blocked`.",
)
class AdminAccessProperties : SelfValidatingProperties {
  @E2eRuntimeMutable
  @DocProperty(
    description =
      "IP addresses or CIDR ranges (IPv4 or IPv6) from which server administrators and supporters " +
        "can use their privileges, e.g. `203.0.113.7` or `10.8.0.0/16`. When empty, access is not restricted.\n\n" +
        ":::warning\n" +
        "When Tolgee runs behind a reverse proxy, also set `tolgee.trusted-proxies`. Otherwise, Tolgee sees " +
        "the address of the proxy instead of the address of the user.\n" +
        ":::\n\n",
  )
  var allowedIps: List<String> = listOf()

  @DocProperty(
    description =
      "Custom message displayed to administrators and supporters whose access is blocked, " +
        "e.g. instructions on how to connect to your VPN.",
    defaultExplanation = "a generic message asking the user to connect to the VPN or an allowed network",
  )
  var blockedMessage: String? = null

  override fun validate() {
    validateIpRanges("tolgee.authentication.admin-access.allowed-ips", allowedIps)
  }
}
