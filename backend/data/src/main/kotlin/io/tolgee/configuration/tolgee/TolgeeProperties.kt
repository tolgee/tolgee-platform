/*
 * Copyright (c) 2020. Tolgee
 */

package io.tolgee.configuration.tolgee

import io.tolgee.configuration.annotations.AdditionalDocsProperties
import io.tolgee.configuration.annotations.DocProperty
import io.tolgee.configuration.tolgee.machineTranslation.LlmProperties
import io.tolgee.configuration.tolgee.machineTranslation.MachineTranslationProperties
import io.tolgee.util.validateIpRanges
import jakarta.annotation.PostConstruct
import org.springframework.boot.context.properties.ConfigurationProperties
import org.springframework.boot.context.properties.NestedConfigurationProperty

@AdditionalDocsProperties(
  [
    DocProperty(
      name = "server",
      prefix = "server",
      displayName = "Server settings",
      description = "These properties are used to configure the server.",
      children = [
        DocProperty(
          name = "port",
          description = "Port on which Tolgee exposes itself.",
          defaultValue = "8080",
        ),
      ],
    ),
    DocProperty(
      name = "spring",
      prefix = "spring",
      displayName = "Spring settings",
      description = "These properties are used to configure Spring framework.",
      children = [
        DocProperty(
          name = "datasource",
          prefix = "spring.datasource",
          displayName = "Data source settings",
          description =
            "Since Tolgee is built on Spring framework, you have to edit following configuration props\n" +
              "to configure its database connection. These properties can be omitted when using\n" +
              "[Postgres autostart](#tolgee-_-postgres-autostart), which is enabled by default.",
          children = [
            DocProperty(
              name = "url",
              description =
                "The url of the datasource in format `jdbc:postgresql://host:port/dbname`. " +
                  "e.g. `jdbc:postgresql://db:5432/postgres`",
              defaultValue = "",
            ),
            DocProperty(
              name = "username",
              description = "Database username. e.g. `postgres`",
              defaultValue = "",
            ),
            DocProperty(
              name = "password",
              description = "Database password. e.g. `postgres`",
              defaultValue = "",
            ),
          ],
        ),
      ],
    ),
  ],
  global = true,
)
@ConfigurationProperties(prefix = "tolgee")
@DocProperty(description = "Configuration specific to Tolgee.", displayName = "Tolgee")
class TolgeeProperties(
  @NestedConfigurationProperty
  var authentication: AuthenticationProperties = AuthenticationProperties(),
  @NestedConfigurationProperty
  var smtp: SmtpProperties = SmtpProperties(),
  @NestedConfigurationProperty
  var sentry: SentryProperties = SentryProperties(),
  @NestedConfigurationProperty
  var oauth2: OAuth2ServerProperties = OAuth2ServerProperties(),
  @DocProperty(hidden = true)
  var chatwootToken: String? = null,
  @DocProperty(hidden = true)
  var intercomAppId: String? = null,
  @DocProperty(hidden = true)
  var capterraTracker: String? = null,
  @DocProperty(hidden = true)
  var ga4Tag: String? = null,
  @DocProperty(hidden = true)
  @NestedConfigurationProperty
  var internal: InternalProperties = InternalProperties(),
  @DocProperty(
    description = "Public base path where files are accessible. Used by the user interface.",
    defaultExplanation = "The root of the same origin.",
  )
  var fileStorageUrl: String = "",
  @DocProperty(description = "Maximum size of uploaded files (in kilobytes).", defaultExplanation = "≈ 50MB")
  var maxUploadFileSize: Int = 51200,
  @DocProperty(description = "Maximum amount of screenshots which can be uploaded per API key.")
  var maxScreenshotsPerKey: Int = 20,
  @NestedConfigurationProperty
  var fileStorage: FileStorageProperties = FileStorageProperties(),
  @DocProperty(
    description =
      "Public URL where Tolgee is accessible. " +
        "Used to generate links to Tolgee (e.g. email confirmation link)." +
        "\n\n" +
        "**Warning:** Not providing this property leads to security issues." +
        "Providing this property is highly " +
        "recommended especially if you are managing publicly accessible Tolgee instance. ",
  )
  var frontEndUrl: String? = null,
  @NestedConfigurationProperty
  var websocket: WebsocketProperties = WebsocketProperties(),
  @DocProperty(description = "Name of the application.", hidden = true)
  var appName: String = "Tolgee",
  @DocProperty(description = "Maximum length of translations.")
  var maxTranslationTextLength: Long = 10000,
  @NestedConfigurationProperty
  var batch: BatchProperties = BatchProperties(),
  @NestedConfigurationProperty
  var notifications: NotificationsProperties = NotificationsProperties(),
  @NestedConfigurationProperty
  var async: AsyncProperties = AsyncProperties(),
  @NestedConfigurationProperty
  var cache: CacheProperties = CacheProperties(),
  @NestedConfigurationProperty
  var recaptcha: ReCaptchaProperties = ReCaptchaProperties(),
  @NestedConfigurationProperty
  var languageTool: LanguageToolProperties = LanguageToolProperties(),
  @NestedConfigurationProperty
  var machineTranslation: MachineTranslationProperties = MachineTranslationProperties(),
  @NestedConfigurationProperty
  var postgresAutostart: PostgresAutostartProperties = PostgresAutostartProperties(),
  @DocProperty(hidden = true)
  @NestedConfigurationProperty
  var mailjet: MailjetProperties = MailjetProperties(),
  @NestedConfigurationProperty
  var import: ImportProperties = ImportProperties(),
  @NestedConfigurationProperty
  var rateLimits: RateLimitProperties = RateLimitProperties(),
  @DocProperty(hidden = true)
  @NestedConfigurationProperty
  var postHog: PostHogProperties = PostHogProperties(),
  @NestedConfigurationProperty
  var telemetry: TelemetryProperties = TelemetryProperties(),
  @NestedConfigurationProperty
  var reviewAsk: ReviewAskProperties = ReviewAskProperties(),
  @NestedConfigurationProperty
  var contentDelivery: ContentDeliveryProperties = ContentDeliveryProperties(),
  @NestedConfigurationProperty
  var webhook: WebhookProperties = WebhookProperties(),
  @NestedConfigurationProperty
  var slack: SlackProperties = SlackProperties(),
  @DocProperty(hidden = true)
  @NestedConfigurationProperty
  var plausible: PlausibleProperties = PlausibleProperties(),
  @DocProperty(
    description = "Maximum amount of languages that can be selected in the Translations view. Set to -1 for no limit.",
  )
  var translationsViewLanguagesLimit: Int = -1,
  @DocProperty(
    description = "LLM Providers configuration",
  )
  @NestedConfigurationProperty
  var llm: LlmProperties = LlmProperties(),
  @DocProperty(
    description =
      "Public URL of the Tolgee API endpoint. While this typically matches the 'frontEndUrl', " +
        "it should be set separately when running the backend on a different URL." +
        "\n\n",
  )
  var backEndUrl: String? = null,
  @DocProperty(
    description =
      "IP addresses or CIDR ranges of the reverse proxies in front of Tolgee. Currently used only by " +
        "`tolgee.authentication.admin-access.allowed-ips`, which ignores the `X-Forwarded-For` header " +
        "unless the request comes from one of these proxies. " +
        "The address of the user is the last one in the header which is not a trusted proxy.\n\n" +
        ":::warning\n" +
        "List only addresses of your proxies. Anyone who can connect to Tolgee from a trusted address " +
        "can pretend to have any IP address.\n" +
        ":::\n\n",
  )
  var trustedProxies: List<String> = listOf(),
  @NestedConfigurationProperty
  var mcp: McpProperties = McpProperties(),
  @NestedConfigurationProperty
  var secretsProxy: SecretsProxyProperties = SecretsProxyProperties(),
) {
  @PostConstruct
  fun validateProperties() {
    validateIpRanges("tolgee.trusted-proxies", trustedProxies)
    validateNestedProperties(this)
  }
}
