package io.tolgee.ee.component.gitIntegration

import org.springframework.beans.factory.annotation.Qualifier
import org.springframework.http.HttpEntity
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpMethod
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.stereotype.Component
import org.springframework.web.client.HttpStatusCodeException
import org.springframework.web.client.ResourceAccessException
import org.springframework.web.client.RestTemplate
import tools.jackson.databind.JsonNode
import tools.jackson.module.kotlin.jacksonObjectMapper
import java.net.URI

/**
 * A failed call to GitHub. It carries GitHub's own message and never the request, so it is safe
 * to show: the request holds tokens and, for the code exchange, the client secret.
 */
class GitHubHttpException(
  val status: Int?,
  val gitHubMessage: String?,
) : RuntimeException("GitHub request failed with status $status")

@Component
class GitHubHttp(
  @Qualifier("gitHubRestTemplate")
  private val restTemplate: RestTemplate,
) {
  private val objectMapper = jacksonObjectMapper()

  fun json(
    method: HttpMethod,
    uri: URI,
    token: String?,
    body: Any? = null,
    accept: String = ACCEPT_JSON,
  ): JsonNode {
    val bytes = bytes(method, uri, token, body, accept) ?: return objectMapper.nullNode()
    return objectMapper.readTree(bytes)
  }

  fun bytes(
    method: HttpMethod,
    uri: URI,
    token: String?,
    body: Any? = null,
    accept: String = ACCEPT_JSON,
  ): ByteArray? {
    val headers = HttpHeaders()
    headers.set(HttpHeaders.ACCEPT, accept)
    headers.set("X-GitHub-Api-Version", API_VERSION)
    token?.let { headers.setBearerAuth(it) }
    body?.let { headers.contentType = MediaType.APPLICATION_JSON }
    try {
      val response = restTemplate.exchange(uri, method, HttpEntity(body, headers), ByteArray::class.java)
      // Redirects are off, so a renamed repository answers 301 with a body that is not the resource.
      if (!response.statusCode.is2xxSuccessful) {
        throw GitHubHttpException(response.statusCode.value(), response.body?.let { readMessage(it) })
      }
      return response.body
    } catch (e: HttpStatusCodeException) {
      throw GitHubHttpException(statusOf(e), readMessage(e.responseBodyAsByteArray))
    } catch (e: ResourceAccessException) {
      throw GitHubHttpException(null, "GitHub could not be reached")
    }
  }

  /** GitHub answers 403 at its rate limits, which must not look like a refused access. */
  private fun statusOf(e: HttpStatusCodeException): Int {
    val headers = e.responseHeaders
    val rateLimited = headers?.getFirst("x-ratelimit-remaining") == "0" || headers?.getFirst("retry-after") != null
    if (rateLimited) return HttpStatus.TOO_MANY_REQUESTS.value()
    return e.statusCode.value()
  }

  private fun readMessage(body: ByteArray): String? {
    return runCatching { objectMapper.readTree(body).get("message")?.asString() }.getOrNull()
  }

  companion object {
    const val ACCEPT_JSON = "application/vnd.github+json"
    const val ACCEPT_RAW = "application/vnd.github.raw+json"
    private const val API_VERSION = "2022-11-28"
  }
}
