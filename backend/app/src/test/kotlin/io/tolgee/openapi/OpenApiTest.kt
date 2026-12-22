package io.tolgee.openapi

import io.tolgee.fixtures.andAssertThatJson
import io.tolgee.fixtures.andIsOk
import io.tolgee.fixtures.andPrettyPrint
import io.tolgee.testing.AbstractControllerTest
import org.junit.jupiter.api.Test
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc

@SpringBootTest
@AutoConfigureMockMvc
class OpenApiTest : AbstractControllerTest() {
  @Test
  fun `accessible with api key is generated`() {
    performGet("/v3/api-docs/Accessible with Project API key (All)").andIsOk.andAssertThatJson {
      node("paths./v2/projects/keys/{keyId}/tags.put.summary")
        .isEqualTo("Tag key")
    }
  }

  @Test
  fun `all internal is generated`() {
    performGet("/v3/api-docs/All Internal - for Tolgee Web application")
      .andIsOk.andPrettyPrint
      .andAssertThatJson {
        node("paths./v2/projects/{projectId}/keys/{keyId}/tags.put.summary")
          .isEqualTo("Tag key")
      }
  }

  @Test
  fun `internal api doesn't contain API key endpoints`() {
    performGet("/v3/api-docs/V2 Internal - for Tolgee Web application")
      .andIsOk.andPrettyPrint
      .andAssertThatJson {
        node("paths").isObject.doesNotContainKey("/v2/projects/languages")
      }
  }

  @Test
  fun `accessible with api key has languages endpoint`() {
    performGet("/v3/api-docs/Accessible with Project API key (All)").andIsOk.andAssertThatJson {
      node("paths").isObject.containsKey("/v2/projects/languages")
    }
  }

  @Test
  fun `all public works`() {
    performGet("/v3/api-docs/Public API (All)").andIsOk.andAssertThatJson {
      node("paths")
        .isObject
        .doesNotContainKey("/v2/projects/languages")
        .containsKey("/v2/projects/{projectId}/languages")
    }
  }

  @Test
  fun `operation ids are numbered as before the move to PathPattern`() {
    performGet("/v3/api-docs/Public API (All)").andIsOk.andAssertThatJson {
      node("paths./v2/projects/{projectId}/translations.get.operationId").isEqualTo("getTranslations")
      node("paths./v2/projects/{projectId}/import.delete.operationId").isEqualTo("cancelImport")
      node("paths./v2/projects/{projectId}.get.operationId").isEqualTo("get_2")
      node("paths./v2/projects/{projectId}/keys.post.operationId").isEqualTo("create_6")
    }
    performGet("/v3/api-docs/Accessible with Project API key (All)").andIsOk.andAssertThatJson {
      node("paths./v2/projects/translations.get.operationId").isEqualTo("getTranslations_1")
    }
    performGet("/v3/api-docs/All Internal - for Tolgee Web application").andIsOk.andAssertThatJson {
      node("paths./v2/projects/with-stats.get.operationId").isEqualTo("getAllWithStatistics")
    }
  }

  @Test
  fun `export response is described as binary`() {
    performGet("/v3/api-docs/Public API (All)").andIsOk.andAssertThatJson {
      listOf("get", "post").forEach { method ->
        val schema = "paths./v2/projects/{projectId}/export.$method.responses.200.content.application/*.schema"
        node("$schema.type").isEqualTo("string")
        node("$schema.format").isEqualTo("binary")
      }
    }
  }

  @Test
  fun `java util Date fields are described as the epoch millis they are serialized as`() {
    performGet("/v3/api-docs/All Internal - for Tolgee Web application").andIsOk.andAssertThatJson {
      val createdAt = "components.schemas.TranslationCommentModel.properties.createdAt"
      node("$createdAt.type").isEqualTo("integer")
      node("$createdAt.format").isEqualTo("int64")
      node("$createdAt.description").isEqualTo("Date when it was created")
    }
  }
}
