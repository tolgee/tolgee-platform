package io.tolgee.component.secretsProxy

import io.tolgee.Metrics
import io.tolgee.component.SchedulingManager
import io.tolgee.configuration.tolgee.TolgeeProperties
import io.tolgee.service.LlmPropertiesService
import io.tolgee.util.Logging
import io.tolgee.util.logger
import org.springframework.beans.factory.annotation.Qualifier
import org.springframework.boot.context.event.ApplicationReadyEvent
import org.springframework.context.annotation.Lazy
import org.springframework.context.event.EventListener
import org.springframework.stereotype.Component
import org.springframework.web.client.HttpStatusCodeException
import org.springframework.web.client.RestTemplate
import java.time.Duration
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

@Component
class SecretsProxyShadowCheck(
  private val matcher: SecretsProxyMatcher,
  private val tolgeeProperties: TolgeeProperties,
  private val llmPropertiesService: LlmPropertiesService,
  private val schedulingManager: SchedulingManager,
  @Lazy @Qualifier("secretsProxyCheckRestTemplate") private val restTemplate: RestTemplate,
  private val metrics: Metrics,
) : Logging {
  private data class Check(
    val route: String,
    val keyName: String?,
    val model: String?,
  )

  private val keyCheckValues = ConcurrentHashMap<List<String>, AtomicInteger>()

  @EventListener(ApplicationReadyEvent::class)
  fun schedule() {
    if (matcher.enabled) {
      schedulingManager.scheduleWithFixedDelay(::runCheck, Duration.ofMinutes(1))
    }
  }

  fun runCheck() {
    try {
      val checks = collectChecks()
      if (checks.isEmpty()) return
      val results = callProxy(checks) ?: return
      checks.zip(results).forEach { (check, result) -> record(check, result) }
    } catch (e: Exception) {
      logger.error("Secrets proxy shadow check failed: ${e.javaClass.simpleName}")
      metrics.secretsProxyAuthCheckCounter("error").increment()
    }
  }

  private fun callProxy(checks: List<Check>): List<String>? {
    val body =
      mapOf(
        "checks" to
          checks.map { c ->
            mapOf("route" to c.route, "keyName" to c.keyName, "model" to c.model).filterValues { it != null }
          },
      )
    val response =
      try {
        restTemplate.postForObject(matcher.routeUrl("auth-check"), body, Map::class.java)
      } catch (e: HttpStatusCodeException) {
        val unauthorized = e.statusCode.value() == 401
        if (unauthorized) {
          logger.error("Secrets proxy rejected the shadow check: the caller secret is not accepted")
        } else {
          logger.error("Secrets proxy shadow check failed with status ${e.statusCode.value()}")
        }
        metrics.secretsProxyAuthCheckCounter(if (unauthorized) "unauthorized" else "error").increment()
        return null
      }
    val results = (response?.get("results") as? List<*>)?.map { (it as? Map<*, *>)?.get("result") as? String }
    if (results == null || results.size != checks.size) {
      logger.error("Secrets proxy shadow check returned an unexpected response")
      metrics.secretsProxyAuthCheckCounter("error").increment()
      return null
    }
    metrics.secretsProxyAuthCheckCounter("ok").increment()
    return results.map { it?.takeIf { result -> result in RESULTS } ?: "error" }
  }

  private fun record(
    check: Check,
    result: String,
  ) {
    val name = check.keyName ?: ""
    val model = check.model ?: ""
    RESULTS.forEach { possible ->
      keyCheckValues
        .computeIfAbsent(listOf(check.route, name, model, possible)) {
          AtomicInteger().also { metrics.registerSecretsProxyKeyCheck(check.route, name, model, possible, it) }
        }.set(if (possible == result) 1 else 0)
    }
    if (result != "ok") {
      logger.warn("Secrets proxy key check not ok: route=${check.route} keyName=$name model=$model result=$result")
    }
  }

  private fun collectChecks(): List<Check> {
    val mt = tolgeeProperties.machineTranslation
    val llm =
      llmPropertiesService
        .getMergedProviders()
        .filter { it.enabled }
        .mapNotNull { provider ->
          val route = provider.apiUrl?.let { matcher.routeOf(it) } ?: return@mapNotNull null
          Check(route, provider.apiKey, if (route == "azure-openai") provider.deployment else provider.model)
        }
    val machineTranslation =
      listOf(
        "deepl" to mt.deepl.useSecretsProxy,
        "google-translate" to mt.google.useSecretsProxy,
        "azure-translate" to mt.azurecognitive.useSecretsProxy,
        "aws-translate" to mt.aws.useSecretsProxy,
      ).filter { it.second }.map { Check(it.first, null, null) }
    val precheck = tolgeeProperties.secretsProxy.precheck.map { Check(it.route, it.keyName, it.model) }
    return (llm + machineTranslation + precheck).distinct()
  }

  companion object {
    private val RESULTS =
      listOf("ok", "unknown_route", "unknown_key", "rejected", "rate_limited", "model_missing", "error")
  }
}
