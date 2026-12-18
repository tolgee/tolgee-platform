package io.tolgee.unit.secretsProxy

import io.tolgee.component.secretsProxy.SecretsProxyMatcher
import io.tolgee.configuration.tolgee.TolgeeProperties
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

class SecretsProxyMatcherTest {
  private fun matcher(url: String?) = SecretsProxyMatcher(TolgeeProperties().apply { secretsProxy.url = url })

  @Test
  fun `matches urls under the proxy`() {
    val matcher = matcher("http://secrets-proxy:8080")
    assertThat(matcher.matches("http://secrets-proxy:8080/openai")).isTrue()
    assertThat(matcher.routeOf("http://secrets-proxy:8080/openai/v1/chat/completions")).isEqualTo("openai")
    assertThat(matcher.routeUrl("openai")).isEqualTo("http://secrets-proxy:8080/openai")
  }

  @Test
  fun `refuses other host, scheme and port`() {
    val matcher = matcher("http://secrets-proxy:8080")
    assertThat(matcher.matches("http://secrets-proxy.evil.com:8080/openai")).isFalse()
    assertThat(matcher.matches("https://secrets-proxy:8080/openai")).isFalse()
    assertThat(matcher.matches("http://secrets-proxy:8081/openai")).isFalse()
    assertThat(matcher.routeOf("http://secrets-proxy:8081/openai")).isNull()
  }

  @Test
  fun `compares the path by segment`() {
    val matcher = matcher("http://p/base")
    assertThat(matcher.matches("http://p/base-evil/x")).isFalse()
    assertThat(matcher.matches("http://p/base/openai")).isTrue()
    assertThat(matcher.routeOf("http://p/base/openai/v1")).isEqualTo("openai")
    assertThat(matcher.routeUrl("openai")).isEqualTo("http://p/base/openai")
  }

  @Test
  fun `trailing slash is normalised`() {
    val withSlash = matcher("http://p/")
    val without = matcher("http://p")
    listOf("http://p/openai", "http://p/", "http://p", "http://q/openai").forEach {
      assertThat(withSlash.matches(it)).isEqualTo(without.matches(it))
    }
    assertThat(withSlash.routeUrl("openai")).isEqualTo(without.routeUrl("openai"))
  }

  @Test
  fun `is disabled and matches nothing without url`() {
    val matcher = matcher(null)
    assertThat(matcher.enabled).isFalse()
    assertThat(matcher.matches("http://p/openai")).isFalse()
  }
}
