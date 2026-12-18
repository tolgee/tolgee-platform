package io.tolgee.configuration.tolgee

import io.tolgee.configuration.annotations.DocProperty
import org.springframework.boot.context.properties.NestedConfigurationProperty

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

  @DocProperty(
    description = "Extra provider keys Tolgee checks through the proxy every minute, besides the configured providers.",
  )
  @NestedConfigurationProperty
  var precheck: MutableList<PrecheckEntry> = mutableListOf()

  class PrecheckEntry {
    @DocProperty(description = "Proxy route, e.g. `openai` or `deepl`.")
    var route: String = ""

    @DocProperty(description = "Key name on the proxy (LLM routes).")
    var keyName: String? = null

    @DocProperty(description = "Model to check (LLM routes).")
    var model: String? = null
  }
}
