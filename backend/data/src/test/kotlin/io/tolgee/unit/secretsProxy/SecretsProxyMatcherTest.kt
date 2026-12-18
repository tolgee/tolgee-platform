package io.tolgee.unit.secretsProxy

import io.tolgee.component.secretsProxy.SecretsProxyMatcher
import io.tolgee.configuration.tolgee.TolgeeProperties
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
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
  fun `route url without proxy url names the missing property`() {
    listOf(null, "").forEach {
      assertThatThrownBy { matcher(it).routeUrl(SecretsProxyMatcher.ROUTE_DEEPL) }
        .isInstanceOf(IllegalStateException::class.java)
        .hasMessageContaining("tolgee.secrets-proxy.url")
    }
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

  @Test
  fun `refuses userinfo`() {
    assertThat(matcher("http://secrets-proxy:8080").matches("http://secrets-proxy:8080@evil.com/openai")).isFalse()
    assertThat(matcher("http://p").matches("http://user@p/openai")).isFalse()
  }

  @Test
  fun `default port equals none and host is case insensitive`() {
    assertThat(matcher("http://p/").matches("http://p:80/openai")).isTrue()
    assertThat(matcher("http://p:80").matches("http://p/openai")).isTrue()
    assertThat(matcher("http://Secrets-Proxy:8080").matches("http://secrets-proxy:8080/openai")).isTrue()
  }

  @Test
  fun `query and fragment are ignored`() {
    val matcher = matcher("http://p/base")
    assertThat(matcher.matches("http://p/base/openai?x=1#f")).isTrue()
    assertThat(matcher.matches("http://p/other?path=/base/openai")).isFalse()
    assertThat(matcher.routeOf("http://p/base/openai?x=1#f")).isEqualTo("openai")
  }

  @Test
  fun `refuses dot segments`() {
    val matcher = matcher("http://p/base")
    listOf(
      "http://p/base/../deepl",
      "http://p/base/%2e%2e/x",
      "http://p/base/%2E%2e/x",
      "http://p/base/./openai",
      "http://p/base/openai/..",
    ).forEach {
      assertThat(matcher.matches(it)).describedAs(it).isFalse()
      assertThat(matcher.routeOf(it)).describedAs(it).isNull()
    }
  }

  @Test
  fun `unparseable url does not match`() {
    assertThat(matcher("http://p").matches("http://p/a b")).isFalse()
    assertThat(matcher("http://p").matches("not a url")).isFalse()
  }
}
