package io.tolgee.configuration.tolgee.machineTranslation

import io.tolgee.configuration.annotations.DocProperty

@DocProperty(
  prefix = "tolgee.machine-translation.deepl",
  description = "See [DeepL's](https://www.deepl.com/) page for more information and applicable pricing.",
  displayName = "DeepL",
)
open class DeeplMachineTranslationProperties(
  @DocProperty(description = "Whether DeepL-powered machine translation is enabled.")
  override var defaultEnabled: Boolean = true,
  @DocProperty(description = "Whether to use DeepL as a primary translation engine.")
  override var defaultPrimary: Boolean = false,
  @DocProperty(description = "DeepL auth key. Both key types (commercial and free) are supported.")
  var authKey: String? = null,
  @DocProperty(description = "DeepL parameters which should be set for deepl api usage (Optional)")
  var optionalParameters: Map<String, String>? = null,
  @DocProperty(
    description =
      "Send this provider's requests through the secrets proxy (`tolgee.secrets-proxy`). " +
        "Its key then lives on the proxy and must not be set here. Setting it also enables the provider.",
  )
  var useSecretsProxy: Boolean = false,
) : MachineTranslationServiceProperties
