package io.tolgee.api.v2.controllers.v2KeyController

import io.tolgee.ProjectAuthControllerTest
import io.tolgee.development.testDataBuilder.data.KeySearchTestData
import io.tolgee.fixtures.andAssertThatJson
import io.tolgee.fixtures.andIsOk
import io.tolgee.fixtures.andPrettyPrint
import io.tolgee.fixtures.node
import io.tolgee.fixtures.retry
import io.tolgee.testing.annotations.ProjectJWTAuthTestMethod
import io.tolgee.testing.assert
import io.tolgee.util.Logging
import io.tolgee.util.logger
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Value
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.core.io.Resource
import kotlin.system.measureTimeMillis

@SpringBootTest
@AutoConfigureMockMvc
class KeyControllerKeySearchTest :
  ProjectAuthControllerTest("/v2/projects/"),
  Logging {
  @Value("classpath:screenshot.png")
  lateinit var screenshotFile: Resource

  lateinit var testData: KeySearchTestData

  @BeforeEach
  fun setup() {
    testData = KeySearchTestData()
  }

  fun saveAndPrepare() {
    testDataService.saveTestData(testData.root)
    userAccount = testData.user
    this.projectSupplier = { testData.projectBuilder.self }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `it searches`() {
    saveAndPrepare()
    performProjectAuthGet("keys/search?search=key&languageTag=de").andAssertThatJson {
      node("_embedded.keys") {
        isArray.hasSize(2)
        node("[0].name").isEqualTo("this-is-key")
        node("[1].name").isEqualTo("this-is-key-2")
      }
    }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `it searches for prefix`() {
    saveAndPrepare()
    performProjectAuthGet("keys/search?search=thi&languageTag=de").andAssertThatJson {
      node("_embedded.keys") {
        isArray.hasSize(2)
        node("[0].name").isEqualTo("this-is-key")
        node("[1].name").isEqualTo("this-is-key-2")
      }
    }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `pageable sort is ignored`() {
    saveAndPrepare()
    performProjectAuthGet("keys/search?search=thi&languageTag=de&sort=id")
      .andIsOk
      .andAssertThatJson {
        node("_embedded.keys[0].name").isEqualTo("this-is-key")
      }

    performProjectAuthGet("keys/search?search=thi&languageTag=de&sort=id,desc")
      .andIsOk
      .andAssertThatJson {
        node("_embedded.keys[0].name").isEqualTo("this-is-key")
      }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `search is not slow`() {
    executeInNewTransaction {
      (1..5000).forEach {
        testData.addRandomKey()
      }
      saveAndPrepare()
    }

    // Warm up JIT, connection pool, and the Postgres query planner for the
    // search endpoint — the first call is consistently much slower than subsequent
    // calls on CI runners, which otherwise skews the timing below. Use the same
    // executeInNewTransaction wrapping as the timed calls so the request runs
    // in the same context.
    executeInNewTransaction {
      performProjectAuthGet("keys/search?search=Hello&languageTag=de").andIsOk
    }
    executeInNewTransaction {
      performProjectAuthGet("keys/search?search=dol&languageTag=de").andIsOk
    }

    retry(retries = 10, exceptionMatcher = {
      it is AssertionError
    }) {
      executeInNewTransaction {
        val time =
          measureTimeMillis {
            performProjectAuthGet("keys/search?search=Hello&languageTag=de")
              .andAssertThatJson {
                node("page.totalElements").isEqualTo(1)
              }.andPrettyPrint
          }

        logger.info("Completed in: $time ms")
        time.assert.isLessThan(10000)
      }
    }

    retry(retries = 10, exceptionMatcher = {
      it is AssertionError
    }) {
      executeInNewTransaction {
        val time =
          measureTimeMillis {
            performProjectAuthGet("keys/search?search=dol&languageTag=de")
              .andAssertThatJson {
                node("page.totalElements").isNumber.isGreaterThan(4000.toBigDecimal())
              }.andPrettyPrint
          }

        logger.info("Completed in: $time ms")
        time.assert.isLessThan(10000)
      }
    }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `removes accents`() {
    saveAndPrepare()

    executeInNewTransaction {
      val time =
        measureTimeMillis {
          performProjectAuthGet("keys/search?search=krasa&languageTag=de")
            .andAssertThatJson {
              node("_embedded.keys") {
                isArray.hasSize(1)
                node("[0].name").isEqualTo("beauty")
              }
            }.andPrettyPrint
        }

      logger.info("Completed in: $time ms")
      time.assert.isLessThan(4000)
    }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `it search in default branch only`() {
    saveAndPrepare()
    performProjectAuthGet("keys/search?search=this-is-branched-key&languageTag=de").andAssertThatJson {
      node("_embedded").isAbsent()
    }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `returns the exact key name first`() {
    (1..30).forEach { addKey("checkout.summary.title.$it", base = "Title $it") }
    addKey("title", base = "Title")
    saveAndPrepare()

    performProjectAuthGet("keys/search?search=title").andAssertThatJson {
      node("page.totalElements").isEqualTo(31)
      node("_embedded.keys[0].name").isEqualTo("title")
    }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `returns the exact key name before similar names with a better matching text`() {
    (1..30).forEach { addKey("title.$it", base = "Title") }
    addKey("title", base = "Welcome aboard")
    saveAndPrepare()

    performProjectAuthGet("keys/search?search=title").andAssertThatJson {
      node("page.totalElements").isEqualTo(31)
      node("_embedded.keys[0].name").isEqualTo("title")
    }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `returns the better match first when the keys have a namespace and all translations`() {
    addKey("orders.detail.cancel.button", base = "Cancel the whole order", german = "Cancel", namespace = "shop")
    addKey("cancel", base = "Cancel", german = "Cancel", namespace = "shop")
    saveAndPrepare()

    performProjectAuthGet("keys/search?search=cancel&languageTag=de").andAssertThatJson {
      node("_embedded.keys") {
        isArray.hasSize(2)
        node("[0].name").isEqualTo("cancel")
        node("[1].name").isEqualTo("orders.detail.cancel.button")
      }
    }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `accents do not make a match worse`() {
    addKey("first", base = "Resume later")
    addKey("other", base = "Résumé")
    saveAndPrepare()

    performProjectAuthGet("keys/search?search=resume").andAssertThatJson {
      node("_embedded.keys") {
        isArray.hasSize(2)
        node("[0].name").isEqualTo("other")
        node("[1].name").isEqualTo("first")
      }
    }
  }

  private fun addKey(
    name: String,
    base: String,
    german: String? = null,
    namespace: String? = null,
  ) {
    testData.projectBuilder.addKey(namespace, name) {
      addTranslation("en", base)
      german?.let { addTranslation("de", it) }
    }
  }
}
