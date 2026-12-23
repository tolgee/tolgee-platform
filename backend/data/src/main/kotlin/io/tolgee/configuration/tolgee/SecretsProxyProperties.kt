package io.tolgee.configuration.tolgee

import io.tolgee.configuration.annotations.DocProperty

@DocProperty(
  prefix = "tolgee.secrets-proxy",
  description =
    "Secrets proxy holds the LLM and machine translation provider keys, so Tolgee does not. " +
      "Tolgee sends key names instead of keys.",
  displayName = "Secrets proxy",
)
class SecretsProxyProperties {
  @DocProperty(description = "Base URL of the secrets proxy. Leave empty to keep the keys in Tolgee.")
  var url: String? = null

  @DocProperty(description = "Secret Tolgee sends to the proxy. At least 32 characters; required when `url` is set.")
  var secret: String? = null
}
