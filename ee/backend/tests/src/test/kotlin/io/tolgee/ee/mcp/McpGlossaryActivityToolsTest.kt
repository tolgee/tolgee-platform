package io.tolgee.ee.mcp

import io.modelcontextprotocol.client.McpSyncClient
import io.tolgee.AbstractMcpTest
import io.tolgee.ActivityTestUtil
import io.tolgee.activity.data.ActivityType
import io.tolgee.component.KeyGenerator
import io.tolgee.constants.Feature
import io.tolgee.development.testDataBuilder.data.GlossaryTestData
import io.tolgee.ee.component.PublicEnabledFeaturesProvider
import io.tolgee.fixtures.OAuth2TestTokens
import io.tolgee.model.Pat
import io.tolgee.model.UserAccount
import io.tolgee.model.activity.ActivityRevision
import io.tolgee.model.enums.Scope
import io.tolgee.repository.oauth2.OAuth2GrantRepository
import io.tolgee.security.oauth2.OAuth2Audience
import io.tolgee.testing.assertions.Assertions.assertThat
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import tools.jackson.databind.JsonNode
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse

/**
 * The acceptance tests of the recovery path: data deleted through REST is rebuilt using only the two activity tools
 * and the create tools, then compared with what was there before.
 */
class McpGlossaryActivityToolsTest : AbstractMcpTest() {
  @Autowired
  private lateinit var enabledFeaturesProvider: PublicEnabledFeaturesProvider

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
  private lateinit var owner: McpSyncClient

  @BeforeEach
  fun setup() {
    enabledFeaturesProvider.forceEnabled = setOf(Feature.GLOSSARY)
    oauth2Tokens = OAuth2TestTokens(oauth2GrantRepository, userAccountService, keyGenerator)
    testData = GlossaryTestData()
    ownerPat = addPat(testData.userOwner)
    memberPat = addPat(testData.userMember)
    unaffiliatedPat = addPat(testData.userUnaffiliated)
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
  fun `a deleted glossary is rebuilt from its activity`() {
    val before = snapshot(testData.glossary.id)
    assertThat(before.assignedProjectIds).isNotEmpty
    assertThat(before.terms).hasSize(4)

    rest("DELETE", "/glossaries/${testData.glossary.id}")

    val revisionId = lastRevisionId(ActivityType.GLOSSARY_DELETE, testData.glossary.id)
    val rebuiltGlossaryId = restore(revisionId, testData.glossary.id)

    assertThat(rebuiltGlossaryId).isNotEqualTo(testData.glossary.id)
    assertThat(snapshot(rebuiltGlossaryId)).isEqualTo(before)
  }

  @Test
  fun `terms deleted in a batch are rebuilt from the activity`() {
    val before = snapshot(testData.glossary.id)

    rest(
      "DELETE",
      "/glossaries/${testData.glossary.id}/terms",
      mapOf("termIds" to listOf(testData.trademarkTerm.id, testData.forbiddenTerm.id)),
    )
    assertThat(snapshot(testData.glossary.id)).isNotEqualTo(before)

    restore(lastRevisionId(ActivityType.GLOSSARY_TERM_DELETE, testData.glossary.id), testData.glossary.id)

    assertThat(snapshot(testData.glossary.id)).isEqualTo(before)
  }

  @Test
  fun `a single deleted term is rebuilt from the activity`() {
    val before = snapshot(testData.glossary.id)

    rest("DELETE", "/glossaries/${testData.glossary.id}/terms/${testData.forbiddenTerm.id}")
    assertThat(snapshot(testData.glossary.id)).isNotEqualTo(before)

    restore(lastRevisionId(ActivityType.GLOSSARY_TERM_DELETE, testData.glossary.id), testData.glossary.id)

    assertThat(snapshot(testData.glossary.id)).isEqualTo(before)
  }

  @Test
  fun `a translation removed by an empty text is rebuilt from the activity`() {
    val before = snapshot(testData.glossary.id)

    rest(
      "POST",
      "/glossaries/${testData.glossary.id}/terms/${testData.forbiddenTerm.id}/translations",
      mapOf("languageTag" to "cs", "text" to ""),
    )
    assertThat(snapshot(testData.glossary.id)).isNotEqualTo(before)

    restore(
      lastRevisionId(ActivityType.GLOSSARY_TERM_TRANSLATION_UPDATE, testData.glossary.id),
      testData.glossary.id,
    )

    assertThat(snapshot(testData.glossary.id)).isEqualTo(before)
  }

  @Test
  fun `translations removed by marking a term non-translatable are rebuilt from the activity`() {
    val before = snapshot(testData.glossary.id)

    rest(
      "PUT",
      "/glossaries/${testData.glossary.id}/terms/${testData.forbiddenTerm.id}",
      mapOf("flagNonTranslatable" to true),
    )
    assertThat(snapshot(testData.glossary.id)).isNotEqualTo(before)

    restore(lastRevisionId(ActivityType.GLOSSARY_TERM_UPDATE, testData.glossary.id), testData.glossary.id)

    assertThat(snapshot(testData.glossary.id)).isEqualTo(before)
  }

  @Test
  fun `list_glossary_activity lists only glossary activity of the organization, newest first`() {
    val hidden = revisionsThatAreNotGlossaryActivityOfTheOrganization()
    rest("DELETE", "/glossaries/${testData.emptyGlossary.id}")
    callToolAndGetJson(owner, "update_glossary", glossary("name" to "Renamed"))

    val all = items(callToolAndGetJson(owner, "list_glossary_activity", org()))
    assertThat(all.map { it["type"].asString() }).isEqualTo(listOf("GLOSSARY_UPDATE", "GLOSSARY_DELETE"))
    assertThat(all.map { it["revisionId"].asLong() }).doesNotContainAnyElementsOf(hidden)
    assertThat(all.first()["authorUsername"].asString()).isEqualTo(testData.userOwner.username)

    val deletions = items(callToolAndGetJson(owner, "list_glossary_activity", org("type" to "GLOSSARY_DELETE")))
    assertThat(deletions.map { it["type"].asString() }).isEqualTo(listOf("GLOSSARY_DELETE"))

    val ofGlossary = callToolAndGetJson(owner, "list_glossary_activity", org("glossaryId" to testData.glossary.id))
    assertThat(items(ofGlossary).map { it["type"].asString() }).isEqualTo(listOf("GLOSSARY_UPDATE"))
  }

  @Test
  fun `list_glossary_activity refuses a type that is no glossary activity`() {
    val result = runCatching { callTool(owner, "list_glossary_activity", org("type" to "CREATE_PROJECT")) }

    assertThat(result.isFailure || result.getOrThrow().isError).isTrue()
  }

  @Test
  fun `a revision of another organization, of a project or of another type is not found`() {
    (revisionsThatAreNotGlossaryActivityOfTheOrganization() + Long.MAX_VALUE).forEach {
      assertToolFails(
        owner,
        "list_glossary_activity_modified_entities",
        org("revisionId" to it),
        expectedError = "resource_not_found",
      )
    }
  }

  @Test
  fun `the activity tools need the glossary feature, membership and the glossaries manage scope`() {
    val arguments = org("revisionId" to 1)

    assertToolFails(createMcpClientWithPat(memberPat.token!!), "list_glossary_activity", org())
    assertToolFails(createMcpClientWithPat(memberPat.token!!), "list_glossary_activity_modified_entities", arguments)
    assertToolFails(
      createMcpClientWithPat(unaffiliatedPat.token!!),
      "list_glossary_activity",
      org(),
      expectedError = "organization_not_found",
    )
    assertToolFails(
      oauthClient(Scope.ORGANIZATION_GLOSSARY_TERMS_MANAGE),
      "list_glossary_activity",
      org(),
      expectedError = "oauth_access_not_allowed",
    )
    assertToolSucceeds(oauthClient(Scope.ORGANIZATION_GLOSSARIES_MANAGE), "list_glossary_activity", org())

    enabledFeaturesProvider.forceEnabled = emptySet()
    assertToolFails(owner, "list_glossary_activity", org(), expectedError = "feature_not_enabled")
    assertToolFails(owner, "list_glossary_activity_modified_entities", arguments, expectedError = "feature_not_enabled")
  }

  @Test
  fun `the REST endpoints return the glossary activity`() {
    rest("DELETE", "/glossaries/${testData.glossary.id}")

    val revisions = objectMapper.readTree(rest("GET", "/glossary-activity").body())
    val revision = revisions["_embedded"]["activities"][0]
    assertThat(revision["type"].asString()).isEqualTo("GLOSSARY_DELETE")

    val entities =
      objectMapper.readTree(
        rest(
          "GET",
          "/glossary-activity/revisions/${revision["revisionId"].asLong()}/modified-entities?size=100",
        ).body(),
      )
    assertThat(entities["_embedded"]["modifiedEntities"].size()).isEqualTo(11)

    assertThat(rest("GET", "/glossary-activity", pat = memberPat, expectedStatus = 403).statusCode()).isEqualTo(403)
  }

  /** Rebuilds what the revision deleted, and returns the id of the glossary the data is in afterwards. */
  private fun restore(
    revisionId: Long,
    glossaryId: Long,
  ): Long {
    val entities = modifiedEntities(revisionId)
    val deletedGlossary = entities.singleOrNull { it["entityClass"].asString() == "Glossary" && it.isDeleted() }
    val targetGlossaryId =
      if (deletedGlossary == null) {
        glossaryId
      } else {
        val projects = deletedGlossary.old("assignedProjects")
        callToolAndGetJson(
          owner,
          "create_glossary",
          org(
            "name" to deletedGlossary.old("name").asString(),
            "baseLanguageTag" to deletedGlossary.old("baseLanguageTag").asString(),
            "assignedProjectIds" to elements(projects).map { it["id"].asLong() },
          ),
        )["id"].asLong()
      }
    val baseLanguageTag =
      callToolAndGetJson(owner, "get_glossary", org("glossaryId" to targetGlossaryId))["baseLanguageTag"].asString()
    val translations = entities.filter { it["entityClass"].asString() == "GlossaryTermTranslation" && it.isDeleted() }
    val newTermIds = mutableMapOf<Long, Long>()

    entities.filter { it["entityClass"].asString() == "GlossaryTerm" }.forEach { term ->
      val termId = term["entityId"].asLong()
      if (!term.isDeleted()) {
        val reverted = term["modifications"].properties().associate { it.key to it.value["old"].asBoolean() }
        callToolAndGetJson(
          owner,
          "update_glossary_term",
          org("glossaryId" to targetGlossaryId, "termId" to termId) + reverted,
        )
        return@forEach
      }
      val baseText =
        translations
          .singleOrNull { it.termId() == termId && it.old("languageTag").asString() == baseLanguageTag }
          ?.old("text")
          ?.asString()
      newTermIds[termId] =
        callToolAndGetJson(
          owner,
          "create_glossary_term",
          org(
            "glossaryId" to targetGlossaryId,
            "text" to (baseText ?: ""),
            "description" to term.old("description").asString(),
            "flagNonTranslatable" to term.old("flagNonTranslatable").asBoolean(),
            "flagCaseSensitive" to term.old("flagCaseSensitive").asBoolean(),
            "flagAbbreviation" to term.old("flagAbbreviation").asBoolean(),
            "flagForbiddenTerm" to term.old("flagForbiddenTerm").asBoolean(),
          ),
        )["id"].asLong()
    }

    translations
      .filterNot { it.termId() in newTermIds && it.old("languageTag").asString() == baseLanguageTag }
      .forEach {
        callToolAndGetJson(
          owner,
          "set_glossary_term_translation",
          org(
            "glossaryId" to targetGlossaryId,
            "termId" to (newTermIds[it.termId()] ?: it.termId()),
            "languageTag" to it.old("languageTag").asString(),
            "text" to it.old("text").asString(),
          ),
        )
      }
    return targetGlossaryId
  }

  private fun JsonNode.old(property: String): JsonNode = this["modifications"][property]["old"]

  private fun JsonNode.isDeleted(): Boolean = this["modifications"].properties().all { it.value["new"].isNull }

  private fun JsonNode.termId(): Long = this["relations"]["term"]["entityId"].asLong()

  private fun modifiedEntities(revisionId: Long): List<JsonNode> {
    val result = mutableListOf<JsonNode>()
    var page = 0
    do {
      val json =
        callToolAndGetJson(
          owner,
          "list_glossary_activity_modified_entities",
          org("revisionId" to revisionId, "page" to page),
        )
      result += items(json)
      page++
    } while (page < json["totalPages"].asInt())
    return result
  }

  private fun lastRevisionId(
    type: ActivityType,
    glossaryId: Long,
  ): Long =
    items(callToolAndGetJson(owner, "list_glossary_activity", org("type" to type.name, "glossaryId" to glossaryId)))
      .first()["revisionId"]
      .asLong()

  private fun snapshot(glossaryId: Long): GlossarySnapshot {
    val glossary = callToolAndGetJson(owner, "get_glossary", org("glossaryId" to glossaryId))
    val terms = items(callToolAndGetJson(owner, "list_glossary_terms", org("glossaryId" to glossaryId)))
    return GlossarySnapshot(
      name = glossary["name"].asString(),
      baseLanguageTag = glossary["baseLanguageTag"].asString(),
      assignedProjectIds = elements(glossary["assignedProjects"]).map { it["id"].asLong() }.toSet(),
      terms =
        terms
          .map { term ->
            TermSnapshot(
              description = term["description"].asString(),
              flags =
                listOf("flagNonTranslatable", "flagCaseSensitive", "flagAbbreviation", "flagForbiddenTerm")
                  .map { term[it].asBoolean() },
              translations =
                elements(term["translations"]).associate {
                  it["languageTag"].asString() to
                    it["text"].asString()
                },
            )
          }.toSet(),
    )
  }

  private data class GlossarySnapshot(
    val name: String,
    val baseLanguageTag: String,
    val assignedProjectIds: Set<Long>,
    val terms: Set<TermSnapshot>,
  )

  private data class TermSnapshot(
    val description: String,
    val flags: List<Boolean>,
    val translations: Map<String, String>,
  )

  private fun revisionsThatAreNotGlossaryActivityOfTheOrganization(): List<Long> {
    val foreignOrganizationId =
      testData.root.data.projects
        .single { it.self.name == "TheEmptyProject" }
        .self.organizationOwner.id
    callToolAndGetJson(
      createMcpClientWithPat(unaffiliatedPat.token!!),
      "create_glossary",
      mapOf("organizationId" to foreignOrganizationId, "name" to "Foreign", "baseLanguageTag" to "en"),
    )
    return listOf(
      executeInNewTransaction { activityTestUtil.getLastRevision()!!.id },
      storeRevision(ActivityType.GLOSSARY_UPDATE, projectId = testData.project.id),
      storeRevision(ActivityType.CREATE_PROJECT, projectId = null),
    )
  }

  private fun storeRevision(
    activityType: ActivityType,
    projectId: Long?,
  ): Long =
    executeInNewTransaction {
      val revision =
        ActivityRevision().apply {
          type = activityType
          organizationId = testData.organization.id
          this.projectId = projectId
          authorId = testData.userOwner.id
        }
      entityManager.persist(revision)
      revision.id
    }

  private fun rest(
    method: String,
    path: String,
    body: Any? = null,
    pat: Pat = ownerPat,
    expectedStatus: Int = 200,
  ): HttpResponse<String> {
    val publisher =
      body?.let { HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(it)) }
        ?: HttpRequest.BodyPublishers.noBody()
    val request =
      HttpRequest
        .newBuilder(URI.create("http://localhost:$port/v2/organizations/${testData.organization.id}$path"))
        .header("X-API-Key", "tgpat_${pat.token}")
        .header("Content-Type", "application/json")
        .method(method, publisher)
        .build()
    val response = HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.ofString())
    assertThat(response.statusCode()).describedAs(response.body()).isEqualTo(expectedStatus)
    return response
  }

  private fun addPat(user: UserAccount): Pat =
    testData.root.data.userAccounts
      .single { it.self === user }
      .addPat { description = "mcp" }
      .self

  private fun oauthClient(vararg scopes: Scope): McpSyncClient =
    createMcpClientWithBearer(
      oauth2Tokens.issue(
        subject = testData.userOwner.id,
        scopes = scopes.map { it.value },
        projectIds = null,
        audience = OAuth2Audience.MCP,
      ),
    )

  private fun items(json: JsonNode): List<JsonNode> = elements(json["items"])

  private fun elements(array: JsonNode): List<JsonNode> = (0 until array.size()).map { array[it] }

  private fun org(vararg others: Pair<String, Any?>) = mapOf("organizationId" to testData.organization.id, *others)

  private fun glossary(vararg others: Pair<String, Any?>) = org("glossaryId" to testData.glossary.id, *others)
}
