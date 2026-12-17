package io.tolgee.ee.api.v2.controllers

import io.tolgee.ProjectAuthControllerTest
import io.tolgee.constants.Feature
import io.tolgee.development.testDataBuilder.data.FindReplaceTestData
import io.tolgee.ee.component.PublicEnabledFeaturesProvider
import io.tolgee.fixtures.andAssertThatJson
import io.tolgee.fixtures.andIsBadRequest
import io.tolgee.fixtures.andIsForbidden
import io.tolgee.fixtures.andIsOk
import io.tolgee.model.activity.ActivityRevision
import io.tolgee.testing.annotations.ProjectJWTAuthTestMethod
import io.tolgee.testing.assert
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired

class AssistantFindReplaceControllerTest : ProjectAuthControllerTest("/v2/projects/") {
  private lateinit var testData: FindReplaceTestData

  @Autowired
  private lateinit var enabledFeaturesProvider: PublicEnabledFeaturesProvider

  @BeforeEach
  fun setup() {
    testData = FindReplaceTestData()
    testDataService.saveTestData(testData.root)
    userAccount = testData.user
    projectSupplier = { testData.project }
  }

  @AfterEach
  fun cleanup() {
    enabledFeaturesProvider.forceEnabled = null
    testDataService.cleanTestData(testData.root)
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `matches a substring ignoring case by default`() {
    matches("en", "dog").andIsOk.andAssertThatJson {
      node("total").isEqualTo(2)
      node("matches[0].keyName").isEqualTo("a-dog")
      node("matches[0].text").isEqualTo("The Dog and the dog")
      node("matches[1].keyName").isEqualTo("d-dog-food")
    }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `case sensitive mode matches the exact case only`() {
    matches("en", "Dog", caseSensitive = true).andIsOk.andAssertThatJson {
      node("total").isEqualTo(1)
      node("matches[0].keyName").isEqualTo("a-dog")
    }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `like wildcard characters are literal`() {
    matches("en", "50%").andIsOk.andAssertThatJson {
      node("total").isEqualTo(1)
      node("matches[0].keyName").isEqualTo("b-percent")
    }
    matches("en", "f_n").andIsOk.andAssertThatJson {
      node("total").isEqualTo(1)
      node("matches[0].keyName").isEqualTo("b-percent")
    }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `pages by key name and reports the total`() {
    matches("en", "o", page = 1, size = 2).andIsOk.andAssertThatJson {
      node("total").isEqualTo(4)
      node("matches").isArray.hasSize(2)
      node("matches[0].keyName").isEqualTo("d-dog-food")
      node("matches[1].keyName").isEqualTo("e-wildcard")
    }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `matches only the requested language`() {
    matches("de", "hund").andIsOk.andAssertThatJson {
      node("total").isEqualTo(1)
      node("matches[0].keyName").isEqualTo("a-dog")
      node("matches[0].text").isEqualTo("Der Hund")
    }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `rejects a blank find`() {
    matches("en", " ").andIsBadRequest
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `apply replaces in all matches but the excluded keys in one revision`() {
    val revisionsBefore = revisionCount()

    apply("en", "dog", "cat", excluded = listOf(keyId("d-dog-food"))).andIsOk.andAssertThatJson {
      node("replacedCount").isEqualTo(1)
    }

    text("a-dog", "en").assert.isEqualTo("The cat and the cat")
    text("d-dog-food", "en").assert.isEqualTo("dog food")
    text("a-dog", "de").assert.isEqualTo("Der Hund")
    (revisionCount() - revisionsBefore).assert.isEqualTo(1)
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `deleted keys and other branches are neither matched nor changed`() {
    matches("en", "dog").andIsOk.andAssertThatJson { node("total").isEqualTo(2) }

    apply("en", "dog", "cat").andIsOk.andAssertThatJson { node("replacedCount").isEqualTo(2) }

    textOf("f-deleted-dog").assert.isEqualTo("deleted dog")
    textOf("h-branch-dog").assert.isEqualTo("branch dog")
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `more than 1000 excluded keys are rejected`() {
    apply("en", "dog", "cat", excluded = (1L..1001L).toList()).andIsBadRequest

    text("a-dog", "en").assert.isEqualTo("The Dog and the dog")
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `a viewer cannot apply`() {
    userAccount = testData.viewer

    apply("en", "dog", "cat").andIsForbidden

    text("a-dog", "en").assert.isEqualTo("The Dog and the dog")
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `a translator applies in their language when the default branch is not protected`() {
    userAccount = testData.germanTranslator

    apply("de", "Hund", "Katze").andIsOk

    text("a-dog", "de").assert.isEqualTo("Der Katze")
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `a protected default branch is refused without the protected-branch permission`() {
    testDataService.cleanTestData(testData.root)
    testData = FindReplaceTestData(protectDefaultBranch = true)
    testDataService.saveTestData(testData.root)
    enabledFeaturesProvider.forceEnabled = setOf(Feature.BRANCHING)
    userAccount = testData.germanTranslator

    apply("de", "Hund", "Katze").andIsForbidden

    text("a-dog", "de").assert.isEqualTo("Der Hund")
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `a language the user may not translate is refused`() {
    userAccount = testData.germanTranslator

    apply("en", "dog", "cat").andIsForbidden

    text("a-dog", "en").assert.isEqualTo("The Dog and the dog")
  }

  private fun matches(
    languageTag: String,
    find: String,
    caseSensitive: Boolean = false,
    page: Int = 0,
    size: Int = 20,
  ) = performProjectAuthGet(
    "assistant/find-replace/matches?languageTag=$languageTag&find=$find" +
      "&caseSensitive=$caseSensitive&page=$page&size=$size",
  )

  private fun apply(
    languageTag: String,
    find: String,
    replace: String,
    excluded: List<Long> = emptyList(),
  ) = performProjectAuthPost(
    "assistant/find-replace/apply",
    mapOf(
      "languageTag" to languageTag,
      "find" to find,
      "replace" to replace,
      "caseSensitive" to false,
      "excludedKeyIds" to excluded,
    ),
  )

  private fun keyId(name: String) = keyService.find(testData.project.id, name, null)!!.id

  private fun text(
    keyName: String,
    languageTag: String,
  ) = executeInNewTransaction {
    keyService
      .find(testData.project.id, keyName, null)!!
      .translations
      .single { it.language.tag == languageTag }
      .text
  }

  private fun textOf(keyName: String) =
    executeInNewTransaction {
      entityManager
        .createQuery(
          "select t.text from Translation t where t.key.project.id = :projectId and t.key.name = :name",
          String::class.java,
        ).setParameter("projectId", testData.project.id)
        .setParameter("name", keyName)
        .singleResult
    }

  private fun revisionCount() =
    executeInNewTransaction {
      entityManager
        .createQuery("from ActivityRevision ar where ar.projectId = :projectId", ActivityRevision::class.java)
        .setParameter("projectId", testData.project.id)
        .resultList.size
    }
}
