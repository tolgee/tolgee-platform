package io.tolgee.ee.assistant

import io.tolgee.component.agentTools.AgentToolResult
import io.tolgee.constants.Feature
import io.tolgee.development.testDataBuilder.data.GlossaryTestData
import io.tolgee.ee.component.PublicEnabledFeaturesProvider
import io.tolgee.ee.service.assistant.AssistantToolRunner
import io.tolgee.model.UserAccount
import io.tolgee.model.glossary.GlossaryTerm
import io.tolgee.testing.AuthorizedControllerTest
import io.tolgee.testing.assert
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.mock.web.MockHttpServletRequest

@SpringBootTest
class AssistantEeToolsTest : AuthorizedControllerTest() {
  @Autowired
  lateinit var toolRunner: AssistantToolRunner

  @Autowired
  lateinit var enabledFeaturesProvider: PublicEnabledFeaturesProvider

  lateinit var testData: GlossaryTestData

  @BeforeEach
  fun setup() {
    enabledFeaturesProvider.forceEnabled = setOf(Feature.GLOSSARY)
    testData = GlossaryTestData()
    testDataService.saveTestData(testData.root)
  }

  @AfterEach
  fun cleanup() {
    testDataService.cleanTestData(testData.root)
    enabledFeaturesProvider.forceEnabled = null
    logout()
  }

  @Test
  fun `list_glossary_terms lists the matching terms of the project's glossaries`() {
    val result =
      run(testData.userOwner, "list_glossary_terms", mapOf("projectId" to testData.project.id, "search" to "app"))

    result.isError.assert.isFalse()
    result.text.assert
      .contains("Apple")
      .contains("Test Glossary")
      .doesNotContain("A.B.C")
  }

  @Test
  fun `list_glossary_terms says when the glossary feature is not enabled`() {
    enabledFeaturesProvider.forceEnabled = emptySet()

    val result = run(testData.userOwner, "list_glossary_terms", mapOf("projectId" to testData.project.id))

    result.isError.assert.isTrue()
    result.text.assert.contains("feature_not_enabled")
  }

  @Test
  fun `create_glossary_terms creates terms with translations`() {
    val result =
      run(
        testData.userMaintainer,
        "create_glossary_terms",
        mapOf(
          "glossaryId" to testData.glossary.id,
          "terms" to
            listOf(
              mapOf("text" to "Tolgee", "description" to "Our product", "translatable" to false),
              mapOf("text" to "Key", "translations" to mapOf("cs" to "Klíč")),
            ),
        ),
      )

    result.isError.assert.isFalse()
    val terms = terms()
    terms["Tolgee"]!!.flagNonTranslatable.assert.isTrue()
    terms["Tolgee"]!!.description.assert.isEqualTo("Our product")
    terms["Key"]!!
      .translations
      .first { it.languageTag == "cs" }
      .text.assert
      .isEqualTo("Klíč")
  }

  @Test
  fun `create_glossary_terms is denied to an organization member`() {
    val before = terms().keys

    val result =
      run(
        testData.userMember,
        "create_glossary_terms",
        mapOf("glossaryId" to testData.glossary.id, "terms" to listOf(mapOf("text" to "Forbidden"))),
      )

    result.isError.assert.isTrue()
    result.text.assert.contains("user_is_not_owner_or_maintainer_of_organization")
    terms().keys.assert.isEqualTo(before)
  }

  @Test
  fun `set_ai_context writes what is given and get_ai_context reads it back`() {
    run(
      testData.userOwner,
      "set_ai_context",
      mapOf(
        "projectId" to testData.project.id,
        "description" to "We sell paper",
        "languageNotes" to listOf(mapOf("language" to "fr", "note" to "Be formal")),
      ),
    ).isError.assert.isFalse()
    run(
      testData.userOwner,
      "set_ai_context",
      mapOf("projectId" to testData.project.id, "description" to "We sell lots of paper"),
    ).isError.assert.isFalse()

    val result = run(testData.userOwner, "get_ai_context", mapOf("projectId" to testData.project.id))

    result.isError.assert.isFalse()
    result.text.assert
      .contains("We sell lots of paper")
      .contains("Be formal")
  }

  @Test
  fun `set_ai_context is denied to a user who is not the organization owner`() {
    val result =
      run(
        testData.userMaintainer,
        "set_ai_context",
        mapOf("projectId" to testData.project.id, "description" to "Overwritten"),
      )

    result.isError.assert.isTrue()
    result.text.assert.doesNotContain("Unknown tool")
    projectService
      .get(testData.project.id)
      .aiTranslatorPromptDescription.assert
      .isNull()
  }

  @Test
  fun `a glossary of another organization is refused`() {
    setSecurityContext(testData.userOwner)
    val unaffiliatedOrganizationId =
      entityManager
        .createQuery(
          "select r.organization.id from OrganizationRole r where r.user.id = :id",
          Long::class.java,
        ).setParameter("id", testData.userUnaffiliated.id)
        .singleResult

    val result =
      toolRunner.run(
        MockHttpServletRequest(),
        unaffiliatedOrganizationId,
        "create_glossary_terms",
        mapOf("glossaryId" to testData.glossary.id, "terms" to listOf(mapOf("text" to "Elsewhere"))),
      )

    result.isError.assert.isTrue()
    result.text.assert.isEqualTo("Glossary ${testData.glossary.id} is not in this organization.")
  }

  private fun run(
    user: UserAccount,
    name: String,
    arguments: Map<String, Any?>,
  ): AgentToolResult {
    setSecurityContext(user)
    return toolRunner.run(MockHttpServletRequest(), testData.project.organizationOwner.id, name, arguments)
  }

  private fun terms(): Map<String, GlossaryTerm> =
    executeInNewTransaction {
      entityManager
        .createQuery(
          "from GlossaryTerm t left join fetch t.translations where t.glossary.id = :id",
          GlossaryTerm::class.java,
        ).setParameter("id", testData.glossary.id)
        .resultList
        .associateBy { term -> term.translations.first { it.languageTag == "en" }.text }
    }
}
