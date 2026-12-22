package io.tolgee.ee.service.document

import io.tolgee.constants.Message
import io.tolgee.exceptions.BadRequestException
import io.tolgee.util.Logging
import io.tolgee.util.logger
import org.springframework.core.io.ByteArrayResource
import org.springframework.http.MediaType
import org.springframework.http.client.SimpleClientHttpRequestFactory
import org.springframework.stereotype.Component
import org.springframework.util.LinkedMultiValueMap
import org.springframework.web.client.RestClient
import org.springframework.web.client.RestClientException
import java.time.Duration

@Component
class GotenbergClient(
  private val properties: DocumentTranslationProperties,
) : Logging {
  private val restClient =
    RestClient
      .builder()
      .requestFactory(
        SimpleClientHttpRequestFactory().apply {
          setConnectTimeout(Duration.ofSeconds(5))
          setReadTimeout(Duration.ofMinutes(2))
        },
      ).build()

  fun requireConfigured() {
    url()
  }

  private fun url() =
    properties.gotenbergUrl?.takeIf { it.isNotBlank() }
      ?: throw BadRequestException(Message.DOCUMENT_RENDERING_NOT_CONFIGURED)

  fun convertDocxToPdf(docx: ByteArray): ByteArray {
    val url = url()
    val body =
      LinkedMultiValueMap<String, Any>().apply {
        add(
          "files",
          object : ByteArrayResource(docx) {
            override fun getFilename() = "document.docx"
          },
        )
      }
    try {
      return restClient
        .post()
        .uri("${url.trimEnd('/')}/forms/libreoffice/convert")
        .contentType(MediaType.MULTIPART_FORM_DATA)
        .body(body)
        .retrieve()
        .body(ByteArray::class.java)
        ?: throw BadRequestException(Message.DOCUMENT_RENDERING_FAILED)
    } catch (e: RestClientException) {
      logger.warn("Gotenberg conversion failed", e)
      throw BadRequestException(Message.DOCUMENT_RENDERING_FAILED)
    }
  }
}
