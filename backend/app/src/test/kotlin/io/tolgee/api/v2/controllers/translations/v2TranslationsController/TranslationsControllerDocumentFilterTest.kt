package io.tolgee.api.v2.controllers.translations.v2TranslationsController

import io.tolgee.ProjectAuthControllerTest
import io.tolgee.development.testDataBuilder.data.DocumentsTestData
import io.tolgee.fixtures.andAssertThatJson
import io.tolgee.fixtures.andIsOk
import io.tolgee.fixtures.satisfies
import io.tolgee.testing.annotations.ProjectJWTAuthTestMethod
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc

@SpringBootTest
@AutoConfigureMockMvc
class TranslationsControllerDocumentFilterTest : ProjectAuthControllerTest("/v2/projects/") {
  lateinit var testData: DocumentsTestData

  @BeforeEach
  fun setup() {
    testData = DocumentsTestData()
    testDataService.saveTestData(testData.root)
    userAccount = testData.user
    projectSupplier = { testData.project }
  }

  @AfterEach
  fun cleanup() {
    testDataService.cleanTestData(testData.root)
  }

  @ProjectJWTAuthTestMethod
  @Test
  fun `returns keys of the document in segment order and ignores sort`() {
    performProjectAuthGet(
      "/translations?filterDocumentId=${testData.document.id}&sort=keyName,desc&languages=en",
    ).andIsOk.andAssertThatJson {
      node("_embedded.keys").isArray.hasSize(3)
      node("_embedded.keys[0].keyName").isEqualTo("doc_c")
      node("_embedded.keys[1].keyName").isEqualTo("doc_a")
      node("_embedded.keys[2].keyName").isEqualTo("doc_b")
      node("page.totalElements").isNumber.isEqualTo(3.toBigDecimal())
    }
  }

  @ProjectJWTAuthTestMethod
  @Test
  fun `pages through the document with cursor`() {
    var cursor = ""
    performProjectAuthGet("/translations?filterDocumentId=${testData.document.id}&size=2")
      .andIsOk
      .andAssertThatJson {
        node("_embedded.keys[1].keyName").isEqualTo("doc_a")
        node("nextCursor").isString.satisfies { cursor = it }
      }

    performProjectAuthGet("/translations?filterDocumentId=${testData.document.id}&size=2&cursor=$cursor")
      .andIsOk
      .andAssertThatJson {
        node("_embedded.keys").isArray.hasSize(1)
        node("_embedded.keys[0].keyName").isEqualTo("doc_b")
      }
  }
}
