package io.tolgee.ee.mcp

import io.modelcontextprotocol.client.McpSyncClient
import io.tolgee.AbstractMcpTest
import io.tolgee.ActivityTestUtil
import io.tolgee.activity.data.ActivityType
import io.tolgee.component.KeyGenerator
import io.tolgee.constants.Feature
import io.tolgee.development.testDataBuilder.data.GlossaryTestData
import io.tolgee.ee.component.PublicEnabledFeaturesProvider
import io.tolgee.ee.repository.glossary.GlossaryRepository
import io.tolgee.ee.repository.glossary.GlossaryTermRepository
import io.tolgee.fixtures.OAuth2TestTokens
import io.tolgee.model.ApiKey
import io.tolgee.model.Pat
import io.tolgee.model.UserAccount
import io.tolgee.model.enums.Scope
import io.tolgee.repository.oauth2.OAuth2GrantRepository
import io.tolgee.security.oauth2.OAuth2Audience
import io.tolgee.testing.assertions.Assertions.assertThat
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import tools.jackson.databind.JsonNode

class McpGlossaryToolsTest : AbstractMcpTest() {
  @Autowired
  private lateinit var enabledFeaturesProvider: PublicEnabledFeaturesProvider

  @Autowired
  private lateinit var glossaryRepository: GlossaryRepository

  @Autowired
  private lateinit var glossaryTermRepository: GlossaryTermRepository

  @Autowired
  private lateinit var activityTestUtil: ActivityTestUtil

  @Autowired
  private lateinit var oauth2GrantRepository: OAuth2GrantRepository

  @Autowired
  private lateinit var keyGenerator: KeyGenerator

  private lateinit var testData: GlossaryTestData
  private lateinit var oauth2Tokens: OAuth2TestTokens
  private lateinit var ownerPat: Pat
  private lateinit var memberPat: Pat
  private lateinit var unaffiliatedPat: Pat
  private lateinit var apiKey: ApiKey
  private lateinit var owner: McpSyncClient

  @BeforeEach
  fun setup() {
    enabledFeaturesProvider.forceEnabled = setOf(Feature.GLOSSARY)
    oauth2Tokens = OAuth2TestTokens(oauth2GrantRepository, userAccountService, keyGenerator)
    testData = GlossaryTestData()
    ownerPat = addPat(testData.userOwner)
    memberPat = addPat(testData.userMember)
    unaffiliatedPat = addPat(testData.userUnaffiliated)
    apiKey =
      testData.root.data.projects
        .single { it.self === testData.project }
        .addApiKey {
          key = "glossary_mcp_pak"
          scopesEnum = Scope.projectAssignable.toMutableSet()
          userAccount = testData.userOwner
        }.self
    testDataService.saveTestData(testData.root)
    owner = createMcpClientWithPat(ownerPat.token!!)
  }

  @AfterEach
  fun cleanup() {
    oauth2Tokens.deleteAll()
    testDataService.cleanTestData(testData.root)
    enabledFeaturesProvider.forceEnabled = null
  }

  @Test
  fun `list_glossaries returns the glossaries of the organization`() {
    val json = callToolAndGetJson(owner, "list_glossaries", org())

    assertThat(items(json).map { it["name"].asString() }).containsExactlyInAnyOrder("Test Glossary", "Empty Glossary")
  }

  @Test
  fun `get_glossary returns the glossary with its assigned projects`() {
    val json = callToolAndGetJson(owner, "get_glossary", glossary())

    assertThat(json["name"].asString()).isEqualTo("Test Glossary")
    assertThat(json["baseLanguageTag"].asString()).isEqualTo("en")
    assertThat(json["assignedProjects"][0]["id"].asLong()).isEqualTo(testData.project.id)
  }

  @Test
  fun `create_glossary creates a glossary and logs the activity for the organization`() {
    val json =
      callToolAndGetJson(
        owner,
        "create_glossary",
        org("name" to "New", "baseLanguageTag" to "de", "assignedProjectIds" to listOf(testData.project.id)),
      )

    executeInNewTransaction {
      val created = glossaryRepository.findById(json["id"].asLong()).get()
      assertThat(created.name).isEqualTo("New")
      assertThat(created.organizationOwner.id).isEqualTo(testData.organization.id)
      assertThat(created.assignedProjects.map { it.id }).isEqualTo(listOf(testData.project.id))
      val revision = activityTestUtil.getLastRevision()!!
      assertThat(revision.type).isEqualTo(ActivityType.GLOSSARY_CREATE)
      assertThat(revision.organizationId).isEqualTo(testData.organization.id)
      assertThat(revision.projectId).isNull()
    }
  }

  @Test
  fun `update_glossary keeps the values of arguments left out`() {
    callToolAndGetJson(owner, "update_glossary", glossary("name" to "Renamed"))

    executeInNewTransaction {
      val updated = glossaryRepository.findById(testData.glossary.id).get()
      assertThat(updated.name).isEqualTo("Renamed")
      assertThat(updated.baseLanguageTag).isEqualTo("en")
      assertThat(updated.assignedProjects.map { it.id }).isEqualTo(listOf(testData.project.id))
    }
  }

  @Test
  fun `delete_glossary refuses a glossary that has terms`() {
    assertToolFails(owner, "delete_glossary", glossary(), expectedError = "glossary_not_empty")

    assertThat(glossaryRepository.findById(testData.glossary.id)).isPresent
  }

  @Test
  fun `delete_glossary deletes an empty glossary`() {
    callToolAndGetJson(owner, "delete_glossary", org("glossaryId" to testData.emptyGlossary.id))

    assertThat(glossaryRepository.findById(testData.emptyGlossary.id)).isEmpty
  }

  @Test
  fun `list_glossary_terms returns the terms with their translations`() {
    val json = callToolAndGetJson(owner, "list_glossary_terms", glossary())

    val terms = items(json)
    assertThat(terms).hasSize(4)
    val forbidden = terms.single { it["id"].asLong() == testData.forbiddenTerm.id }
    assertThat(forbidden["flagForbiddenTerm"].asBoolean()).isTrue()
    val translations = forbidden["translations"]
    assertThat(
      (0 until translations.size()).associate {
        translations[it]["languageTag"].asString() to
          translations[it]["text"].asString()
      },
    ).isEqualTo(mapOf("en" to "fun", "cs" to "zábava"))
  }

  @Test
  fun `create_glossary_term creates a term with its base language text`() {
    val json =
      callToolAndGetJson(
        owner,
        "create_glossary_term",
        glossary("text" to "Tolgee", "description" to "The product", "flagCaseSensitive" to true),
      )

    assertThat(json["text"].asString()).isEqualTo("Tolgee")
    val created = glossaryTermRepository.findById(json["id"].asLong()).get()
    assertThat(created.description).isEqualTo("The product")
    assertThat(created.flagCaseSensitive).isTrue()
    assertThat(created.flagForbiddenTerm).isFalse()
  }

  @Test
  fun `create_glossary_term refuses a text over 50 characters`() {
    assertToolFails(owner, "create_glossary_term", glossary("text" to "a".repeat(51)), expectedError = "text")
  }

  @Test
  fun `update_glossary_term keeps the values of arguments left out`() {
    val json =
      callToolAndGetJson(
        owner,
        "update_glossary_term",
        glossary("termId" to testData.trademarkTerm.id, "description" to "Changed"),
      )

    assertThat(json["text"].asString()).isEqualTo("Apple")
    val updated = glossaryTermRepository.findById(testData.trademarkTerm.id).get()
    assertThat(updated.description).isEqualTo("Changed")
    assertThat(updated.flagNonTranslatable).isTrue()
    assertThat(updated.flagCaseSensitive).isTrue()
  }

  @Test
  fun `delete_glossary_terms deletes the terms`() {
    callToolAndGetJson(
      owner,
      "delete_glossary_terms",
      glossary("termIds" to listOf(testData.term.id, testData.forbiddenTerm.id)),
    )

    assertThat(glossaryTermRepository.findById(testData.term.id)).isEmpty
    assertThat(glossaryTermRepository.findById(testData.forbiddenTerm.id)).isEmpty
    assertThat(glossaryTermRepository.findById(testData.trademarkTerm.id)).isPresent
  }

  @Test
  fun `delete_glossary_terms refuses more than 100 ids`() {
    assertToolFails(
      owner,
      "delete_glossary_terms",
      glossary("termIds" to (0L..100L).map { testData.term.id + it }),
      expectedError = "between 1 and 100 IDs",
    )

    assertThat(glossaryTermRepository.findById(testData.term.id)).isPresent
  }

  @Test
  fun `set_glossary_term_translation sets a translation and an empty text deletes it`() {
    val arguments = glossary("termId" to testData.term.id, "languageTag" to "de")

    val set = callToolAndGetJson(owner, "set_glossary_term_translation", arguments + ("text" to "Begriff"))
    assertThat(set["text"].asString()).isEqualTo("Begriff")
    assertThat(translationsOf(testData.term.id)).isEqualTo(mapOf("en" to "Term", "de" to "Begriff"))

    callToolAndGetJson(owner, "set_glossary_term_translation", arguments + ("text" to ""))
    assertThat(translationsOf(testData.term.id)).isEqualTo(mapOf("en" to "Term"))
  }

  @Test
  fun `set_glossary_term_translation refuses a blank language tag`() {
    assertToolFails(
      owner,
      "set_glossary_term_translation",
      glossary("termId" to testData.term.id, "languageTag" to " ", "text" to "x"),
      expectedError = "languageTag",
    )
  }

  @Test
  fun `the tools fail when the glossary feature is not enabled`() {
    enabledFeaturesProvider.forceEnabled = emptySet()

    assertToolFails(owner, "list_glossaries", org(), expectedError = "feature_not_enabled")
    assertToolFails(owner, "create_glossary_term", glossary("text" to "x"), expectedError = "feature_not_enabled")
  }

  @Test
  fun `an organization the user is no member of is not found`() {
    val outsider = createMcpClientWithPat(unaffiliatedPat.token!!)

    assertToolFails(outsider, "list_glossaries", org(), expectedError = "organization_not_found")
    assertToolFails(
      outsider,
      "delete_glossary_terms",
      glossary("termIds" to listOf(testData.term.id)),
      "organization_not_found",
    )
    assertThat(glossaryTermRepository.findById(testData.term.id)).isPresent
  }

  @Test
  fun `a glossary addressed through another organization is not found`() {
    val outsider = createMcpClientWithPat(unaffiliatedPat.token!!)
    val ownOrganization = mapOf("organizationId" to foreignProject.organizationOwner.id)

    assertToolFails(
      outsider,
      "get_glossary",
      ownOrganization + ("glossaryId" to testData.glossary.id),
      "glossary_not_found",
    )
    assertToolFails(
      outsider,
      "delete_glossary_terms",
      ownOrganization + mapOf("glossaryId" to testData.glossary.id, "termIds" to listOf(testData.term.id)),
      "glossary_not_found",
    )
    assertThat(glossaryTermRepository.findById(testData.term.id)).isPresent
  }

  @Test
  fun `a member reads but cannot write`() {
    val member = createMcpClientWithPat(memberPat.token!!)

    assertToolSucceeds(member, "list_glossaries", org())
    assertToolSucceeds(member, "list_glossary_terms", glossary())
    assertToolFails(member, "create_glossary", org("name" to "New", "baseLanguageTag" to "en"))
    assertToolFails(member, "update_glossary", glossary("name" to "Renamed"))
    assertToolFails(member, "delete_glossary", org("glossaryId" to testData.emptyGlossary.id))
    assertToolFails(member, "create_glossary_term", glossary("text" to "x"))
    assertToolFails(member, "update_glossary_term", glossary("termId" to testData.term.id, "description" to "x"))
    assertToolFails(member, "delete_glossary_terms", glossary("termIds" to listOf(testData.term.id)))
    assertToolFails(
      member,
      "set_glossary_term_translation",
      glossary("termId" to testData.term.id, "languageTag" to "de", "text" to "x"),
    )
  }

  @Test
  fun `a project API key is refused`() {
    val pak = createMcpClientWithPak(apiKey.encodedKey!!)

    assertToolFails(pak, "list_glossaries", org(), expectedError = "pak_access_not_allowed")
  }

  @Test
  fun `an OAuth token holding the glossary scopes manages glossaries`() {
    val client = oauthClient(Scope.ORGANIZATION_GLOSSARIES_MANAGE, Scope.ORGANIZATION_GLOSSARY_TERMS_MANAGE)

    assertToolSucceeds(client, "list_glossaries", org())
    assertToolSucceeds(client, "update_glossary", glossary("name" to "Renamed"))
    assertToolSucceeds(client, "create_glossary_term", glossary("text" to "x"))
  }

  @Test
  fun `an OAuth token without the glossary scopes is offered the tools but refused`() {
    val client = oauthClient(Scope.KEYS_VIEW)

    assertThat(client.listTools().tools().map { it.name() }).contains("list_glossaries", "create_glossary")
    assertToolFails(client, "list_glossaries", org(), expectedError = "oauth_access_not_allowed")
    assertToolFails(
      client,
      "update_glossary",
      glossary("name" to "Renamed"),
      expectedError = "oauth_access_not_allowed",
    )
    assertToolFails(
      oauthClient(Scope.ORGANIZATION_GLOSSARIES_MANAGE),
      "create_glossary_term",
      glossary("text" to "x"),
      expectedError = "oauth_access_not_allowed",
    )
  }

  @Test
  fun `an OAuth token holding only the project creation scope cannot read glossaries`() {
    val client = oauthClient(Scope.ORGANIZATION_PROJECTS_CREATE)

    assertToolFails(client, "list_glossaries", org(), expectedError = "oauth_access_not_allowed")
    assertToolFails(client, "get_glossary", glossary(), expectedError = "oauth_access_not_allowed")
    assertToolFails(client, "list_glossary_terms", glossary(), expectedError = "oauth_access_not_allowed")
  }

  @Test
  fun `an OAuth token of a plain member holding a glossary scope reads glossaries`() {
    val client = oauthClient(Scope.ORGANIZATION_GLOSSARY_TERMS_MANAGE, user = testData.userMember)

    assertToolSucceeds(client, "list_glossaries", org())
    assertToolSucceeds(client, "get_glossary", glossary())
    assertToolSucceeds(client, "list_glossary_terms", glossary())
    assertToolFails(client, "create_glossary_term", glossary("text" to "x"))
  }

  @Test
  fun `a project-bound OAuth token holding glossary scopes reaches no glossary of its project's organization`() {
    val client =
      oauthClient(
        Scope.ORGANIZATION_GLOSSARIES_MANAGE,
        Scope.ORGANIZATION_GLOSSARY_TERMS_MANAGE,
        projectId = testData.project.id,
      )

    assertToolFails(client, "list_glossaries", org(), expectedError = "oauth_access_not_allowed")
    assertToolFails(
      client,
      "update_glossary",
      glossary("name" to "Renamed"),
      expectedError = "oauth_access_not_allowed",
    )
  }

  @Test
  fun `an all-projects OAuth token bound to another organization is refused`() {
    val client =
      oauthClient(
        Scope.ORGANIZATION_GLOSSARIES_MANAGE,
        Scope.ORGANIZATION_GLOSSARY_TERMS_MANAGE,
        organizationId = foreignProject.organizationOwner.id,
      )

    assertToolFails(client, "list_glossaries", org(), expectedError = "oauth_access_not_allowed")
    assertToolFails(
      client,
      "update_glossary",
      glossary("name" to "Renamed"),
      expectedError = "oauth_access_not_allowed",
    )
    assertToolFails(
      client,
      "create_glossary_term",
      glossary("text" to "x"),
      expectedError = "oauth_access_not_allowed",
    )
  }

  @Test
  fun `an OAuth token bound to the organization manages its glossaries`() {
    val client = oauthClient(Scope.ORGANIZATION_GLOSSARIES_MANAGE, organizationId = testData.organization.id)

    assertToolSucceeds(client, "update_glossary", glossary("name" to "Renamed"))
  }

  @Test
  fun `list_project_glossaries returns only the glossaries assigned to the project`() {
    val json = callToolAndGetJson(owner, "list_project_glossaries", mapOf("projectId" to testData.project.id))
    val unassigned =
      callToolAndGetJson(
        owner,
        "list_project_glossaries",
        mapOf("projectId" to testData.anotherProject.id),
      )

    assertThat(items(json).map { it["name"].asString() }).containsExactlyInAnyOrder("Test Glossary", "Empty Glossary")
    assertThat(items(unassigned)).isEmpty()
  }

  @Test
  fun `get_glossary_highlights finds a term in a text`() {
    val text = "This is a Term to find"
    val json = callToolAndGetJson(owner, "get_glossary_highlights", highlightArguments(text))

    val highlight = items(json).single()
    val start = text.indexOf("Term")
    assertThat(highlight["start"].asInt()).isEqualTo(start)
    assertThat(highlight["end"].asInt()).isEqualTo(start + "Term".length)
    assertThat(highlight["glossaryId"].asLong()).isEqualTo(testData.glossary.id)
    assertThat(highlight["term"]["id"].asLong()).isEqualTo(testData.term.id)
    assertThat(highlight["term"]["translations"][0]["text"].asString()).isEqualTo("Term")
  }

  @Test
  fun `get_glossary_highlights refuses a blank language tag`() {
    assertToolFails(
      owner,
      "get_glossary_highlights",
      highlightArguments() + ("languageTag" to " "),
      expectedError = "languageTag",
    )
  }

  @Test
  fun `an OAuth token for a single project reads its glossaries and no other project's`() {
    val client = oauthClient(Scope.TRANSLATIONS_VIEW, projectId = testData.project.id)
    val other = oauthClient(Scope.TRANSLATIONS_VIEW, projectId = testData.anotherProject.id)

    assertToolSucceeds(client, "list_project_glossaries", mapOf("projectId" to testData.project.id))
    assertToolSucceeds(client, "get_glossary_highlights", highlightArguments())
    assertToolFails(
      other,
      "list_project_glossaries",
      mapOf("projectId" to testData.project.id),
      expectedError = "user_has_no_project_access",
    )
    assertToolFails(
      other,
      "get_glossary_highlights",
      highlightArguments(),
      expectedError = "user_has_no_project_access",
    )
  }

  @Test
  fun `the project glossary tools need the glossary feature`() {
    enabledFeaturesProvider.forceEnabled = emptySet()

    assertToolFails(
      owner,
      "list_project_glossaries",
      mapOf("projectId" to testData.project.id),
      expectedError = "feature_not_enabled",
    )
    assertToolFails(owner, "get_glossary_highlights", highlightArguments(), expectedError = "feature_not_enabled")
  }

  private fun highlightArguments(text: String = "This is a Term to find") =
    mapOf("projectId" to testData.project.id, "text" to text, "languageTag" to "en")

  private val foreignProject
    get() =
      testData.root.data.projects
        .single { it.self.name == "TheEmptyProject" }
        .self

  private fun addPat(user: UserAccount): Pat =
    testData.root.data.userAccounts
      .single { it.self === user }
      .addPat { description = "mcp" }
      .self

  private fun oauthClient(
    vararg scopes: Scope,
    projectId: Long? = null,
    user: UserAccount = testData.userOwner,
    organizationId: Long? = null,
  ): McpSyncClient =
    createMcpClientWithBearer(
      oauth2Tokens.issue(
        subject = user.id,
        scopes = scopes.map { it.value },
        projectIds = projectId?.let { listOf(it) },
        audience = OAuth2Audience.MCP,
        organizationId = organizationId,
      ),
    )

  private fun translationsOf(termId: Long): Map<String, String> =
    executeInNewTransaction {
      glossaryTermRepository
        .findById(termId)
        .get()
        .translations
        .associate { it.languageTag to it.text }
    }

  private fun items(json: JsonNode): List<JsonNode> = (0 until json["items"].size()).map { json["items"][it] }

  private fun org(vararg others: Pair<String, Any?>) = mapOf("organizationId" to testData.organization.id, *others)

  private fun glossary(vararg others: Pair<String, Any?>) = org("glossaryId" to testData.glossary.id, *others)
}
