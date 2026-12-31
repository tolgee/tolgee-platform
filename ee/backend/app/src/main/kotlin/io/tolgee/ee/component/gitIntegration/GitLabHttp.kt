package io.tolgee.ee.component.gitIntegration

import org.springframework.beans.factory.annotation.Qualifier
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpMethod
import org.springframework.http.MediaType
import org.springframework.stereotype.Component
import org.springframework.web.client.RestTemplate
import tools.jackson.databind.JsonNode
import tools.jackson.module.kotlin.jacksonObjectMapper
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.URI
import java.time.Duration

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
  ): ByteArray? = exchange(method, uri, token, body).body.takeIf { it.isNotEmpty() }

  /** The headers of a HEAD request, which GitLab answers for a file without sending its content. */
  fun head(
    uri: URI,
    token: String,
  ): HttpHeaders = exchange(HttpMethod.HEAD, uri, token, null).headers

  private class Answer(
    val headers: HttpHeaders,
    val body: ByteArray,
  )

  /**
   * The address of a self-managed GitLab is entered by a user, so the answer is not trusted to end:
   * it is read up to a size and a time, also when it is an error. That is why the request does not
   * go through the template's own reading of the answer, only through its guarded connection.
   */
  private fun exchange(
    method: HttpMethod,
    uri: URI,
    token: String,
    body: Any?,
  ): Answer {
    val deadline = System.nanoTime() + CALL_TIME.toNanos()
    try {
      val request = restTemplate.requestFactory.createRequest(uri, method)
      request.headers.set(TOKEN_HEADER, token)
      if (body != null) {
        request.headers.contentType = MediaType.APPLICATION_JSON
        request.body.write(objectMapper.writeValueAsBytes(body))
      }
      request.execute().use { response ->
        val bytes = readLimited(response.body, deadline)
        // Redirects are off, so a moved project answers 301 with a body that is not the resource.
        val status = response.statusCode
        if (!status.is2xxSuccessful) throw GitLabHttpException(status.value(), readMessage(bytes))
        return Answer(response.headers, bytes)
      }
    } catch (e: IOException) {
      throw GitLabHttpException(null, "GitLab could not be reached")
    }
  }

  private fun readLimited(
    input: InputStream,
    deadline: Long,
  ): ByteArray {
    val read = ByteArrayOutputStream()
    val buffer = ByteArray(BUFFER_BYTES)
    while (true) {
      val count = input.read(buffer)
      if (count < 0) return read.toByteArray()
      read.write(buffer, 0, count)
      if (read.size() > MAX_ANSWER_BYTES) throw GitLabHttpException(null, "The answer of GitLab is too large")
      if (System.nanoTime() > deadline) throw GitLabHttpException(null, "GitLab took too long to answer")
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
    private const val BUFFER_BYTES = 8 * 1024
    const val MAX_ANSWER_BYTES = 32 * 1024 * 1024
    private val CALL_TIME: Duration = Duration.ofSeconds(60)
  }
}
