package io.tolgee.ee.component.gitIntegration

import org.springframework.beans.factory.annotation.Qualifier
import org.springframework.http.HttpEntity
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpMethod
import org.springframework.http.MediaType
import org.springframework.http.ResponseEntity
import org.springframework.stereotype.Component
import org.springframework.web.client.HttpStatusCodeException
import org.springframework.web.client.ResourceAccessException
import org.springframework.web.client.RestTemplate
import tools.jackson.databind.JsonNode
import tools.jackson.module.kotlin.jacksonObjectMapper
import java.net.URI

/**
 * A failed call to GitLab. It carries GitLab's own message and never the request, which holds the
 * access token, so it is safe to show.
 */
class GitLabHttpException(
  val status: Int?,
  val gitLabMessage: String?,
) : RuntimeException("GitLab request failed with status $status") {
  /** GitLab's message, or the status when it sent none, as a gateway in front of it does. */
  val detail: String? get() = gitLabMessage ?: status?.let { "GitLab answered with status $it" }
}

@Component
class GitLabHttp(
  @Qualifier("gitLabRestTemplate")
  private val restTemplate: RestTemplate,
) {
  private val objectMapper = jacksonObjectMapper()

  fun json(
    method: HttpMethod,
    uri: URI,
    token: String,
    body: Any? = null,
  ): JsonNode {
    val bytes = bytes(method, uri, token, body) ?: return objectMapper.nullNode()
    try {
      return objectMapper.readTree(bytes)
    } catch (e: Exception) {
      // An address that is not a GitLab answers with a page.
      throw GitLabHttpException(null, "The answer is not from the GitLab API")
    }
  }

  fun bytes(
    method: HttpMethod,
    uri: URI,
    token: String,
    body: Any? = null,
  ): ByteArray? = exchange(method, uri, token, body).body

  /** The headers of a HEAD request, which GitLab answers for a file without sending its content. */
  fun head(
    uri: URI,
    token: String,
  ): HttpHeaders = exchange(HttpMethod.HEAD, uri, token, null).headers

  private fun exchange(
    method: HttpMethod,
    uri: URI,
    token: String,
    body: Any?,
  ): ResponseEntity<ByteArray> {
    val headers = HttpHeaders()
    headers.set(TOKEN_HEADER, token)
    body?.let { headers.contentType = MediaType.APPLICATION_JSON }
    try {
      val response = restTemplate.exchange(uri, method, HttpEntity(body, headers), ByteArray::class.java)
      // Redirects are off, so a moved project answers 301 with a body that is not the resource.
      if (!response.statusCode.is2xxSuccessful) throw GitLabHttpException(response.statusCode.value(), null)
      return response
    } catch (e: HttpStatusCodeException) {
      throw GitLabHttpException(e.statusCode.value(), readMessage(e.responseBodyAsByteArray))
    } catch (e: ResourceAccessException) {
      throw GitLabHttpException(null, "GitLab could not be reached")
    }
  }

  /** GitLab puts a text or, for a refused field, an object under `message`. */
  private fun readMessage(body: ByteArray): String? {
    val answer = runCatching { objectMapper.readTree(body) }.getOrNull() ?: return null
    val message = answer.get("message") ?: answer.get("error_description") ?: answer.get("error") ?: return null
    if (message.isContainer) return message.toString()
    return message.asString()
  }

  companion object {
    private const val TOKEN_HEADER = "PRIVATE-TOKEN"
  }
}
