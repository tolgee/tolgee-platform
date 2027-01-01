package io.tolgee.secretsProxy

import io.tolgee.fixtures.FakeSecretsProxy
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.Test
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse

class FakeSecretsProxyTest {
  @Test
  fun `accepts the requests the real route table accepts`() {
    assertThat(status("POST", "/deepl/v2/translate")).isEqualTo(200)
    assertThat(status("GET", "/google-translate/language/translate/v2?format=text&q=a&source=en&target=de"))
      .isEqualTo(200)
    assertThat(status("POST", "/google-translate/language/translate/v2", "x-http-method-override" to "GET"))
      .isEqualTo(200)
    assertThat(status("POST", "/azure-translate/translate?api-version=3.0&to=de")).isEqualTo(200)
    assertThat(status("POST", "/aws-translate/")).isEqualTo(200)
  }

  @Test
  fun `unknown path or wrong method is 404`() {
    assertThat(status("POST", "/nope")).isEqualTo(404)
    assertThat(status("GET", "/deepl/v2/translate")).isEqualTo(404)
    assertThat(status("POST", "/google-translate/language/translate/v2")).isEqualTo(404)
    assertThat(status("POST", "/google-translate/language/translate/v2", "x-http-method-override" to "PUT"))
      .isEqualTo(404)
    assertThat(status("GET", "/auth-check")).isEqualTo(404)
  }

  @Test
  fun `unknown or repeated query param is 400`() {
    assertThat(status("GET", "/google-translate/language/translate/v2?q=a&key=k")).isEqualTo(400)
    assertThat(status("POST", "/azure-translate/translate?to=de&to=cs")).isEqualTo(400)
    assertThat(status("POST", "/deepl/v2/translate?a=b")).isEqualTo(400)
  }

  @Test
  fun `llm route without key name header is 401`() {
    fake.respond("/openai/v1/chat/completions", 200, "{}")
    assertThat(status("POST", "/openai/v1/chat/completions")).isEqualTo(401)
    assertThat(status("POST", "/openai/v1/chat/completions", "authorization" to "Bearer openai-1")).isEqualTo(200)
  }

  private fun status(
    method: String,
    pathAndQuery: String,
    header: Pair<String, String>? = null,
  ): Int {
    val request =
      HttpRequest
        .newBuilder(URI(fake.url() + pathAndQuery))
        .method(method, HttpRequest.BodyPublishers.ofString("{}"))
    header?.let { request.header(it.first, it.second) }
    return HttpClient.newHttpClient().send(request.build(), HttpResponse.BodyHandlers.discarding()).statusCode()
  }

  companion object {
    private val fake = FakeSecretsProxy()

    @JvmStatic
    @AfterAll
    fun stop() = fake.close()
  }
}
