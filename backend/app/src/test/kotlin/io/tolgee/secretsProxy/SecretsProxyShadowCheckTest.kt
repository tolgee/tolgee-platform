package io.tolgee.secretsProxy

import io.micrometer.core.instrument.MeterRegistry
import io.tolgee.AbstractSpringTest
import io.tolgee.Metrics
import io.tolgee.component.SchedulingManager
import io.tolgee.component.secretsProxy.SecretsProxyHeaderInterceptor
import io.tolgee.component.secretsProxy.SecretsProxyMatcher
import io.tolgee.component.secretsProxy.SecretsProxyShadowCheck
import io.tolgee.configuration.tolgee.SecretsProxyProperties.PrecheckEntry
import io.tolgee.configuration.tolgee.TolgeeProperties
import io.tolgee.configuration.tolgee.machineTranslation.LlmProperties
import io.tolgee.fixtures.FakeSecretsProxy
import io.tolgee.model.enums.LlmProviderType
import io.tolgee.service.LlmPropertiesService
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.clearInvocations
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.test.context.DynamicPropertyRegistry
import org.springframework.test.context.DynamicPropertySource
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.web.client.RestTemplate
import tools.jackson.databind.json.JsonMapper
import java.time.Duration

@SpringBootTest
@MockitoBean(types = [SchedulingManager::class])
class SecretsProxyShadowCheckTest : AbstractSpringTest() {
  @Autowired
  lateinit var shadowCheck: SecretsProxyShadowCheck

  @Autowired
  lateinit var meterRegistry: MeterRegistry

  @Autowired
  lateinit var metrics: Metrics

  @BeforeEach
  fun clear() {
    clearInvocations(schedulingManager)
    fake.reset()
  }

  @Test
  fun `sends configured and precheck pairs`() {
    answerAllOk()
    shadowCheck.runCheck()
    val request = fake.requests.last { it.path == "/auth-check" }
    assertThat(request.headers["x-tolgee-proxy-secret"]).isEqualTo(SECRET)
    val checks =
      JsonMapper().readTree(request.body)["checks"].values().map {
        listOf("route", "keyName", "model").joinToString("|") { key -> it[key]?.asString() ?: "-" }
      }
    assertThat(checks).isEqualTo(
      listOf("openai|openai-high-1|gpt-4.1", "deepl|-|-", "anthropic|anthropic-high-1|claude-x"),
    )
  }

  @Test
  fun `ok updates metrics`() {
    answerAllOk()
    val before = counter("ok")
    shadowCheck.runCheck()
    assertThat(counter("ok")).isEqualTo(before + 1)
    assertThat(gauge("openai", "openai-high-1", "gpt-4.1", "ok")).isEqualTo(1.0)
    assertThat(gauge("openai", "openai-high-1", "gpt-4.1", "rejected")).isEqualTo(0.0)
    assertThat(gauge("deepl", "", "", "ok")).isEqualTo(1.0)
    assertThat(gauge("anthropic", "anthropic-high-1", "claude-x", "ok")).isEqualTo(1.0)
  }

  @Test
  fun `non ok result flips the gauges`() {
    fake.respond(
      "/auth-check",
      200,
      """{"results":[{"result":"rejected"},{"result":"ok"},{"result":"model_missing"}]}""",
    )
    shadowCheck.runCheck()
    assertThat(gauge("openai", "openai-high-1", "gpt-4.1", "rejected")).isEqualTo(1.0)
    assertThat(gauge("openai", "openai-high-1", "gpt-4.1", "ok")).isEqualTo(0.0)
    assertThat(gauge("anthropic", "anthropic-high-1", "claude-x", "model_missing")).isEqualTo(1.0)
  }

  @Test
  fun `401 counts unauthorized and keeps gauges`() {
    answerAllOk()
    shadowCheck.runCheck()
    fake.respond("/auth-check", 401, """{"error":"nope"}""")
    val before = counter("unauthorized")
    shadowCheck.runCheck()
    assertThat(counter("unauthorized")).isEqualTo(before + 1)
    assertThat(gauge("openai", "openai-high-1", "gpt-4.1", "ok")).isEqualTo(1.0)
  }

  @Test
  fun `connection refused counts error and does not throw`() {
    val dead = FakeSecretsProxy()
    val deadUrl = dead.url()
    dead.close()
    val check =
      checkFor {
        it.secretsProxy.url = deadUrl
        it.secretsProxy.precheck.add(PrecheckEntry().apply { route = "deepl" })
      }
    val before = counter("error")
    check.runCheck()
    assertThat(counter("error")).isEqualTo(before + 1)
  }

  @Test
  fun `scheduled every minute when proxy url set`() {
    shadowCheck.schedule()
    verify(schedulingManager).scheduleWithFixedDelay(any(), eq(Duration.ofMinutes(1)))
  }

  @Test
  fun `azure openai sends deployment as model`() {
    val check = checkFor { it.llm.providers.add(azureProvider()) }
    fake.respond("/auth-check", 200, """{"results":[{"result":"ok"}]}""")
    check.runCheck()
    val body = JsonMapper().readTree(fake.requests.last { it.path == "/auth-check" }.body)["checks"].values().single()
    assertThat(body["route"].asString()).isEqualTo("azure-openai")
    assertThat(body["model"].asString()).isEqualTo("dep-1")
  }

  @Test
  fun `disabled llm provider is not checked`() {
    val check =
      checkFor {
        it.llm.providers.add(
          LlmProperties.LlmProvider(name = "on", apiUrl = fake.url() + "/openai", apiKey = "openai-on-1", model = "m"),
        )
        it.llm.providers.add(
          LlmProperties.LlmProvider(
            enabled = false,
            name = "off",
            apiUrl = fake.url() + "/openai",
            apiKey = "openai-off-1",
            model = "m",
          ),
        )
      }
    fake.respond("/auth-check", 200, """{"results":[{"result":"ok"}]}""")
    check.runCheck()
    val checks = JsonMapper().readTree(fake.requests.last { it.path == "/auth-check" }.body)["checks"].values()
    assertThat(checks.map { it["keyName"].asString() }).containsExactly("openai-on-1")
  }

  @Test
  fun `provider-defaults supply api-url and model`() {
    val check =
      checkFor {
        it.llm.providerDefaults["gpt"] =
          LlmProperties.LlmProviderDefaults(apiUrl = fake.url() + "/openai", model = "gpt-5")
        it.llm.providers.add(LlmProperties.LlmProvider(name = "gpt", apiKey = "openai-low-1"))
      }
    fake.respond("/auth-check", 200, """{"results":[{"result":"ok"}]}""")
    check.runCheck()
    val body = JsonMapper().readTree(fake.requests.last { it.path == "/auth-check" }.body)["checks"].values().single()
    assertThat(body["route"].asString()).isEqualTo("openai")
    assertThat(body["keyName"].asString()).isEqualTo("openai-low-1")
    assertThat(body["model"].asString()).isEqualTo("gpt-5")
  }

  @Test
  fun `unknown result marks only that pair error`() {
    fake.respond(
      "/auth-check",
      200,
      """{"results":[{"result":"brand_new"},{"result":"ok"},{"result":"ok"}]}""",
    )
    val before = counter("ok")
    shadowCheck.runCheck()
    assertThat(counter("ok")).isEqualTo(before + 1)
    assertThat(gauge("openai", "openai-high-1", "gpt-4.1", "error")).isEqualTo(1.0)
    assertThat(gauge("openai", "openai-high-1", "gpt-4.1", "ok")).isEqualTo(0.0)
    assertThat(gauge("deepl", "", "", "ok")).isEqualTo(1.0)
  }

  @Test
  fun `no pairs means no request and no counter`() {
    val check = checkFor {}
    val before = listOf("ok", "unauthorized", "error").map { counter(it) }
    check.runCheck()
    assertThat(fake.requests.filter { it.path == "/auth-check" }).isEmpty()
    assertThat(listOf("ok", "unauthorized", "error").map { counter(it) }).isEqualTo(before)
  }

  @Test
  fun `not scheduled when proxy url empty`() {
    val scheduling = mock<SchedulingManager>()
    checkFor(scheduling) { it.secretsProxy.url = null }.schedule()
    verify(scheduling, never()).scheduleWithFixedDelay(any(), any())
  }

  private fun restTemplateFor(properties: TolgeeProperties) =
    RestTemplate().also { it.interceptors.add(SecretsProxyHeaderInterceptor(SecretsProxyMatcher(properties))) }

  private fun azureProvider() =
    LlmProperties.LlmProvider(
      name = "azure",
      type = LlmProviderType.OPENAI_AZURE,
      apiUrl = fake.url() + "/azure-openai",
      apiKey = "azure-openai-1",
      deployment = "dep-1",
    )

  private fun checkFor(
    scheduling: SchedulingManager = mock<SchedulingManager>(),
    configure: (TolgeeProperties) -> Unit,
  ): SecretsProxyShadowCheck {
    val properties = TolgeeProperties()
    properties.secretsProxy.url = fake.url()
    properties.secretsProxy.secret = SECRET
    configure(properties)
    return SecretsProxyShadowCheck(
      SecretsProxyMatcher(properties),
      properties,
      LlmPropertiesService(properties, null),
      scheduling,
      restTemplateFor(properties),
      metrics,
    )
  }

  private fun answerAllOk() =
    fake.respond(
      "/auth-check",
      200,
      """{"results":[{"result":"ok"},{"result":"ok"},{"result":"ok"}]}""",
    )

  private fun counter(result: String) =
    meterRegistry.counter("tolgee.secrets_proxy.auth_check", "result", result).count()

  private fun gauge(
    route: String,
    name: String,
    model: String,
    result: String,
  ) = meterRegistry
    .get("tolgee.secrets_proxy.key_check")
    .tags("route", route, "name", name, "model", model, "result", result)
    .gauge()
    .value()

  companion object {
    private const val SECRET = "01234567890123456789012345678901"
    private val fake = FakeSecretsProxy()

    @JvmStatic
    @DynamicPropertySource
    fun properties(registry: DynamicPropertyRegistry) {
      registry.add("tolgee.secrets-proxy.url") { fake.url() }
      registry.add("tolgee.secrets-proxy.secret") { SECRET }
      registry.add("tolgee.machine-translation.deepl.use-secrets-proxy") { "true" }
      registry.add("tolgee.llm.providers[0].name") { "proxied" }
      registry.add("tolgee.llm.providers[0].type") { "OPENAI" }
      registry.add("tolgee.llm.providers[0].api-url") { fake.url() + "/openai" }
      registry.add("tolgee.llm.providers[0].api-key") { "openai-high-1" }
      registry.add("tolgee.llm.providers[0].model") { "gpt-4.1" }
      registry.add("tolgee.secrets-proxy.precheck[0].route") { "anthropic" }
      registry.add("tolgee.secrets-proxy.precheck[0].key-name") { "anthropic-high-1" }
      registry.add("tolgee.secrets-proxy.precheck[0].model") { "claude-x" }
      registry.add("tolgee.secrets-proxy.precheck[1].route") { "openai" }
      registry.add("tolgee.secrets-proxy.precheck[1].key-name") { "openai-high-1" }
      registry.add("tolgee.secrets-proxy.precheck[1].model") { "gpt-4.1" }
    }

    @JvmStatic
    @AfterAll
    fun stop() = fake.close()
  }
}
