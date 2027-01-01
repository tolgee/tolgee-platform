package io.tolgee.configuration.tolgee

import io.tolgee.configuration.annotations.DocProperty

@DocProperty(
  prefix = "tolgee.rate-limits",
  displayName = "Rate limits",
  description =
    "Configuration of the rate limit behavior of the server.\n" +
      "Rate limits are used to protect against server overload and/or abuse, and are enabled by default.\n\n" +
      "You can disable global, per-endpoint and auth-related rate limits, or configure global rate limits.\n" +
      "Per-endpoint and auth-related rate limits are fixed and cannot be configured.\n\n",
)
class RateLimitProperties(
  @DocProperty(
    description =
      "To turn all rate limits off, set this value to `false`.\n\n" +
        ":::danger\n" +
        "This field is **deprecated** and will be removed with Tolgee 4. If set to `false`, it will take priority\n" +
        "over the more granular `global-limits`, `endpoint-limits` and `authentication-limits` and all limits\n" +
        "will be disabled.\n" +
        ":::\n\n",
  )
  @Deprecated(message = "Use `global-limits`, `endpoint-limits` and `authentication-limits` individually instead.")
  var enabled: Boolean = true,
  @DocProperty(description = "Control whether global limits on the API are enabled or not.")
  var globalLimits: Boolean = true,
  @DocProperty(
    description =
      "Control whether per-endpoint limits on the API are enabled or not.\n" +
        "Does not affect authentication-related endpoints, these are controlled by `authentication-limits`.",
  )
  var endpointLimits: Boolean = true,
  @DocProperty(
    description =
      "Control whether per-endpoint limits on authentication-related endpoints are enabled or not.\n" +
        ":::warning\n" +
        "It is **strongly** recommended to keep these limits enabled. They act as a protection layer against\n" +
        "brute-force attacks on the login and sign-up prompts and on the endpoints that check or change\n" +
        "the credentials of a signed-in user (password, two-factor authentication, passkeys).\n" +
        ":::\n\n",
  )
  var authenticationLimits: Boolean = true,
  @DocProperty(description = "Amount of requests an IP address can do in a single time window.")
  var ipRequestLimit: Int = 20_000,
  @DocProperty(
    description = "Size, in milliseconds, of the time window for IP-based limiting.",
    defaultExplanation = "= 5 minutes",
  )
  var ipRequestWindow: Long = 5 * 60 * 1000,
  @DocProperty(description = "Amount of requests a user can do in a single time window.")
  var userRequestLimit: Int = 400,
  @DocProperty(
    description = "Size, in milliseconds, of the time window for user-based limiting.",
    defaultExplanation = "= 1 minute",
  )
  var userRequestWindow: Long = 1 * 60 * 1000,
  var emailVerificationRequestLimit: Int = 2,
  var emailVerificationRequestWindow: Long = 1 * 60 * 1000,
  var emailVerificationRequestLimitEnabled: Boolean = true,
  @DocProperty(description = "Amount of export requests a user can do in a single time window.")
  var exportRequestLimit: Int = 100,
  @DocProperty(description = "Size, in milliseconds, of the time window for export-based limiting.")
  var exportRequestWindow: Long = 5 * 60 * 1000,
  @DocProperty(description = "Amount of translation requests a user can do in a single time window.")
  var translationRequestLimit: Int = 100,
  @DocProperty(
    description = "Size, in milliseconds, of the time window for translation-based limiting.",
    defaultExplanation = "= 5 minutes",
  )
  var translationRequestWindow: Long = 5 * 60 * 1000,
  @DocProperty(description = "Amount of activity requests a user can do in a single time window.")
  var activityRequestLimit: Int = 100,
  @DocProperty(
    description = "Size, in milliseconds, of the time window for activity-based limiting.",
    defaultExplanation = "= 5 minutes",
  )
  var activityRequestWindow: Long = 5 * 60 * 1000,
  @DocProperty(
    description =
      "Number of rate limit violations before the server stops responding to the client.\n" +
        "After this threshold, the connection is dropped without sending a response body, saving bandwidth.\n" +
        "Set to 0 to disable connection dropping (always send 429 responses).",
  )
  var maxStrikesBeforeBlock: Int = 3,
  @DocProperty(
    description =
      "Time window, in milliseconds, after which strikes are reset if the client behaves well.\n" +
        "If a client doesn't hit rate limits for this duration, their strike count is reset to zero.",
    defaultExplanation = "= 1 minute",
  )
  var strikeResetWindowMs: Long = 60_000,
  @DocProperty(
    description =
      "Maximum time, in milliseconds, a request waits for the internal per-bucket lock before it is\n" +
        "rejected with a `429` response. This prevents requests from queueing on a heavily contended\n" +
        "rate limit bucket and exhausting the server's worker threads.",
  )
  var lockWaitMs: Long = 500,
  @DocProperty(
    description =
      "Maximum number of requests processed concurrently (per node) for a single rate limit bucket.\n" +
        "Requests above this cap are rejected immediately with a `429` response, without waiting for\n" +
        "the bucket lock. This protects the server's worker threads when a single client floods the\n" +
        "API, while leaving room for legitimate bursts (e.g. an app fetching many namespaces in\n" +
        "parallel on startup). Set to 0 to disable the cap.",
  )
  var maxConcurrentPerBucket: Int = 50,
)
