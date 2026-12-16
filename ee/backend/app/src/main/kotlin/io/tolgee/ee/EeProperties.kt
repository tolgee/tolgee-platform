package io.tolgee.ee

import io.tolgee.configuration.annotations.DocProperty
import io.tolgee.configuration.tolgee.validateNestedProperties
import jakarta.annotation.PostConstruct
import org.springframework.boot.context.properties.ConfigurationProperties

@ConfigurationProperties(prefix = "tolgee.ee")
class EeProperties(
  @DocProperty(hidden = true)
  var licenseServer: String = "https://app.tolgee.io",
  @DocProperty(hidden = true)
  var licenseServerConnectTimeoutInMs: Long = 5_000,
  /**
   * Usage reports run inside the transaction of the write that triggered them, which waits for
   * this long when the licence server stops answering.
   */
  @DocProperty(hidden = true)
  var licenseServerResponseTimeoutInMs: Long = 15_000,
  @DocProperty(hidden = true)
  var reportUsageFixedDelayInMs: Long = 60_000,
  /**
   * How often the instance word count may be recomputed. Much longer than the keys and seats
   * cadence, because counting words is a full-instance aggregation.
   */
  @DocProperty(hidden = true)
  var reportWordsMinIntervalInMs: Long = 15 * 60_000,
  /**
   * Enables scheduled reporting of usage data to Tolgee.
   *
   * In tests, this will be set to false and enabled only for specific tests.
   */
  @DocProperty(hidden = true)
  var scheduledReportingEnabled: Boolean = true,
  /**
   * How often is the license checked with Tolgee Cloud
   */
  @DocProperty(hidden = true)
  var checkPeriodInMs: Long = 1000 * 60 * 5,
) {
  // Keep: nested SelfValidatingProperties are validated only through this call (see SelfValidatingProperties).
  @PostConstruct
  fun validateProperties() {
    validateNestedProperties(this)
  }
}
