package io.tolgee.unit.secretsProxy

import io.tolgee.component.secretsProxy.SecretsProxy
import io.tolgee.configuration.tolgee.TolgeeProperties
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.Test

class SecretsProxyTest {
  private fun proxyAt(url: String?) = SecretsProxy(TolgeeProperties().apply { secretsProxy.url = url })

  @Test
  fun `matches urls under the proxy`() {
    val secretsProxy = proxyAt("http://secrets-proxy:8080")
    assertThat(secretsProxy.matches("http://secrets-proxy:8080/openai")).isTrue()
    assertThat(secretsProxy.routeOf("http://secrets-proxy:8080/openai/v1/chat/completions")).isEqualTo("openai")
    assertThat(secretsProxy.routeUrl("openai")).isEqualTo("http://secrets-proxy:8080/openai")
  }

  @Test
  fun `route url without proxy url names the missing property`() {
    listOf(null, "").forEach {
      assertThatThrownBy { proxyAt(it).routeUrl(SecretsProxy.ROUTE_DEEPL) }
        .isInstanceOf(IllegalStateException::class.java)
        .hasMessageContaining("tolgee.secrets-proxy.url")
    }
  }

  @Test
  fun `refuses other host, scheme and port`() {
    val secretsProxy = proxyAt("http://secrets-proxy:8080")
    assertThat(secretsProxy.matches("http://secrets-proxy.evil.com:8080/openai")).isFalse()
    assertThat(secretsProxy.matches("https://secrets-proxy:8080/openai")).isFalse()
    assertThat(secretsProxy.matches("http://secrets-proxy:8081/openai")).isFalse()
    assertThat(secretsProxy.routeOf("http://secrets-proxy:8081/openai")).isNull()
  }

  @Test
  fun `compares the path by segment`() {
    val secretsProxy = proxyAt("http://p/base")
    assertThat(secretsProxy.matches("http://p/base-evil/x")).isFalse()
    assertThat(secretsProxy.matches("http://p/base/openai")).isTrue()
    assertThat(secretsProxy.routeOf("http://p/base/openai/v1")).isEqualTo("openai")
    assertThat(secretsProxy.routeUrl("openai")).isEqualTo("http://p/base/openai")
  }

  @Test
  fun `trailing slash is normalised`() {
    val withSlash = proxyAt("http://p/")
    val without = proxyAt("http://p")
    listOf("http://p/openai", "http://p/", "http://p", "http://q/openai").forEach {
      assertThat(withSlash.matches(it)).isEqualTo(without.matches(it))
    }
    assertThat(withSlash.routeUrl("openai")).isEqualTo(without.routeUrl("openai"))
  }

  @Test
  fun `is disabled and matches nothing without url`() {
    val secretsProxy = proxyAt(null)
    assertThat(secretsProxy.enabled).isFalse()
    assertThat(secretsProxy.matches("http://p/openai")).isFalse()
  }

  @Test
  fun `refuses userinfo`() {
    assertThat(proxyAt("http://secrets-proxy:8080").matches("http://secrets-proxy:8080@evil.com/openai")).isFalse()
    assertThat(proxyAt("http://p").matches("http://user@p/openai")).isFalse()
  }

  @Test
  fun `default port equals none and host is case insensitive`() {
    assertThat(proxyAt("http://p/").matches("http://p:80/openai")).isTrue()
    assertThat(proxyAt("http://p:80").matches("http://p/openai")).isTrue()
    assertThat(proxyAt("http://Secrets-Proxy:8080").matches("http://secrets-proxy:8080/openai")).isTrue()
  }

  @Test
  fun `query and fragment are ignored`() {
    val secretsProxy = proxyAt("http://p/base")
    assertThat(secretsProxy.matches("http://p/base/openai?x=1#f")).isTrue()
    assertThat(secretsProxy.matches("http://p/other?path=/base/openai")).isFalse()
    assertThat(secretsProxy.routeOf("http://p/base/openai?x=1#f")).isEqualTo("openai")
  }

  @Test
  fun `refuses dot segments`() {
    val secretsProxy = proxyAt("http://p/base")
    listOf(
      "http://p/base/../deepl",
      "http://p/base/%2e%2e/x",
      "http://p/base/%2E%2e/x",
      "http://p/base/./openai",
      "http://p/base/openai/..",
    ).forEach {
      assertThat(secretsProxy.matches(it)).describedAs(it).isFalse()
      assertThat(secretsProxy.routeOf(it)).describedAs(it).isNull()
    }
  }

  @Test
  fun `unparseable url does not match`() {
    assertThat(proxyAt("http://p").matches("http://p/a b")).isFalse()
    assertThat(proxyAt("http://p").matches("not a url")).isFalse()
  }
}
