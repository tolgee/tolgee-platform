package io.tolgee.activity

import io.tolgee.ProjectAuthControllerTest
import io.tolgee.batch.BatchJobService
import io.tolgee.development.testDataBuilder.data.BaseTestData
import io.tolgee.fixtures.andIsOk
import io.tolgee.fixtures.waitFor
import io.tolgee.model.key.Key
import io.tolgee.testing.annotations.ProjectJWTAuthTestMethod
import io.tolgee.testing.assert
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import tools.jackson.databind.JsonNode

/** Pins what tagging and untagging write to the activity log and what the activity API returns for it. */
class TagActivityTest : ProjectAuthControllerTest("/v2/projects/") {
  @Autowired
  lateinit var batchJobService: BatchJobService

  private lateinit var untagged: Key
  private lateinit var draft: Key
  private lateinit var stable: Key

  @BeforeEach
  fun setup() {
    val testData = BaseTestData()
    testData.projectBuilder.apply {
      untagged = addKey { name = "untagged" }.self
      draft =
        addKey { name = "draft" }
          .build {
            addTag("draft-1")
            addTag("draft-2")
            addTag("web")
          }.self
      stable = addKey { name = "stable" }.build { addTag("web") }.self
      addKey { name = "namespaced" }.build {
        setNamespace("namespace")
        addTag("draft-1")
      }
    }
    testDataService.saveTestData(testData.root)
    userAccount = testData.user
    projectSupplier = { testData.projectBuilder.self }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `complex operation tags filtered and other keys`() {
    complex(
      "filterKeys" to
        listOf(
          mapOf("id" to draft.id),
          mapOf("name" to "untagged"),
          mapOf("name" to "namespaced", "namespace" to "namespace"),
        ),
      "tagFiltered" to listOf("new", "web"),
      "tagOther" to listOf("other"),
    )
    assertStored(
      """
      COMPLEX_TAG_OPERATION by user
        ADD KeyMeta(untagged): tags [] -> [new, web] | data {} | relations [key=Key(untagged)]
        MOD KeyMeta(draft): tags [draft-1, draft-2, web] -> [draft-1, draft-2, new, web] | data {} | relations [key=Key(draft)]
        MOD KeyMeta(namespaced): tags [draft-1] -> [draft-1, new, web] | data {} | relations [key=Key(namespaced)]
        MOD KeyMeta(stable): tags [web] -> [other, web] | data {} | relations [key=Key(stable)]
        described by Key(draft): {name=draft} | relations []
        described by Key(namespaced): {name=namespaced} | relations [namespace=Namespace(namespace)]
        described by Key(stable): {name=stable} | relations []
        described by Key(untagged): {name=untagged} | relations []
        described by Namespace(namespace): {name=namespace} | relations []
      """,
    )
    assertApi(
      type = "COMPLEX_TAG_OPERATION",
      counts = mapOf("KeyMeta" to 4),
      tagChanges =
        listOf(
          "draft: [draft-1, draft-2, web] -> [draft-1, draft-2, new, web]",
          "namespaced: [draft-1] -> [draft-1, new, web]",
          "stable: [web] -> [other, web]",
          "untagged: [] -> [new, web]",
        ),
    )
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `complex operation tags and untags at once`() {
    complex(
      "filterTag" to listOf("draft-1"),
      "tagFiltered" to listOf("production"),
      "untagFiltered" to listOf("draft-*"),
      "tagOther" to listOf("other"),
      "untagOther" to listOf("web"),
    )
    assertStored(
      """
      COMPLEX_TAG_OPERATION by user
        ADD KeyMeta(untagged): tags [] -> [other] | data {} | relations [key=Key(untagged)]
        MOD KeyMeta(draft): tags [draft-1, draft-2, web] -> [production, web] | data {} | relations [key=Key(draft)]
        MOD KeyMeta(namespaced): tags [draft-1] -> [production] | data {} | relations [key=Key(namespaced)]
        MOD KeyMeta(stable): tags [web] -> [other] | data {} | relations [key=Key(stable)]
        described by Key(draft): {name=draft} | relations []
        described by Key(namespaced): {name=namespaced} | relations [namespace=Namespace(namespace)]
        described by Key(stable): {name=stable} | relations []
        described by Key(untagged): {name=untagged} | relations []
        described by Namespace(namespace): {name=namespace} | relations []
      """,
    )
    assertApi(
      type = "COMPLEX_TAG_OPERATION",
      counts = mapOf("KeyMeta" to 4),
      tagChanges =
        listOf(
          "draft: [draft-1, draft-2, web] -> [production, web]",
          "namespaced: [draft-1] -> [production]",
          "stable: [web] -> [other]",
          "untagged: [] -> [other]",
        ),
    )
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `complex operation adds and removes the same tag`() {
    complex(
      "filterKeys" to listOf(mapOf("name" to "untagged"), mapOf("name" to "draft")),
      "tagFiltered" to listOf("web"),
      "untagFiltered" to listOf("web"),
    )
    assertStored(
      """
      COMPLEX_TAG_OPERATION by user
        ADD KeyMeta(untagged):  | data {} | relations [key=Key(untagged)]
        MOD KeyMeta(draft): tags [draft-1, draft-2, web] -> [draft-1, draft-2] | data {} | relations [key=Key(draft)]
        described by Key(draft): {name=draft} | relations []
        described by Key(untagged): {name=untagged} | relations []
      """,
    )
    assertApi(
      type = "COMPLEX_TAG_OPERATION",
      counts = mapOf("KeyMeta" to 2),
      tagChanges =
        listOf(
          "draft: [draft-1, draft-2, web] -> [draft-1, draft-2]",
        ),
    )
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `complex operation stores only keys it changes`() {
    complex(
      "filterTagNot" to listOf("missing"),
      "tagFiltered" to listOf("web"),
      "untagFiltered" to listOf("missing"),
    )
    assertStored(
      """
      COMPLEX_TAG_OPERATION by user
        ADD KeyMeta(untagged): tags [] -> [web] | data {} | relations [key=Key(untagged)]
        MOD KeyMeta(namespaced): tags [draft-1] -> [draft-1, web] | data {} | relations [key=Key(namespaced)]
        described by Key(namespaced): {name=namespaced} | relations [namespace=Namespace(namespace)]
        described by Key(untagged): {name=untagged} | relations []
        described by Namespace(namespace): {name=namespace} | relations []
      """,
    )
    assertApi(
      type = "COMPLEX_TAG_OPERATION",
      counts = mapOf("KeyMeta" to 2),
      tagChanges =
        listOf(
          "namespaced: [draft-1] -> [draft-1, web]",
          "untagged: [] -> [web]",
        ),
    )
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `complex operation without a change stores nothing`() {
    complex("filterTag" to listOf("web"), "tagFiltered" to listOf("web"))
    complex("filterTag" to listOf("web"), "untagFiltered" to listOf("missing"))
    assertStored("")
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `single key is tagged and untagged`() {
    val webTagId = tagService.find(project, "web")!!.id
    performProjectAuthPut("keys/${untagged.id}/tags", mapOf("name" to "new")).andIsOk
    performProjectAuthPut("keys/${draft.id}/tags", mapOf("name" to "new")).andIsOk
    performProjectAuthPut("keys/${draft.id}/tags", mapOf("name" to "new")).andIsOk
    performProjectAuthDelete("keys/${draft.id}/tags/$webTagId").andIsOk
    assertStored(
      """
      KEY_TAGS_EDIT by user
        ADD KeyMeta(untagged): tags [] -> [new] | data {} | relations [key=Key(untagged)]
        described by Key(untagged): {name=untagged} | relations []
      KEY_TAGS_EDIT by user
        MOD KeyMeta(draft): tags [draft-1, draft-2, web] -> [draft-1, draft-2, new, web] | data {} | relations [key=Key(draft)]
        described by Key(draft): {name=draft} | relations []
      KEY_TAGS_EDIT by user
        MOD KeyMeta(draft): tags [draft-1, draft-2, new, web] -> [draft-1, draft-2, new] | data {} | relations [key=Key(draft)]
        described by Key(draft): {name=draft} | relations []
      """,
    )
    assertApi(
      type = "KEY_TAGS_EDIT",
      counts = null,
      tagChanges =
        listOf(
          "draft: [draft-1, draft-2, new, web] -> [draft-1, draft-2, new]",
        ),
    )
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `batch job tags keys`() {
    batch("tag-keys", "web", "new")
    assertStored(
      """
      BATCH_TAG_KEYS by user
        ADD KeyMeta(untagged): tags [] -> [new, web] | data {} | relations [key=Key(untagged)]
        MOD KeyMeta(draft): tags [draft-1, draft-2, web] -> [draft-1, draft-2, new, web] | data {} | relations [key=Key(draft)]
        MOD KeyMeta(stable): tags [web] -> [new, web] | data {} | relations [key=Key(stable)]
        described by Key(draft): {name=draft} | relations []
        described by Key(stable): {name=stable} | relations []
        described by Key(untagged): {name=untagged} | relations []
      """,
    )
    assertApi(
      type = "BATCH_TAG_KEYS",
      counts = mapOf("KeyMeta" to 3),
      tagsParam = listOf("web", "new"),
      tagChanges =
        listOf(
          "draft: [draft-1, draft-2, web] -> [draft-1, draft-2, new, web]",
          "stable: [web] -> [new, web]",
          "untagged: [] -> [new, web]",
        ),
    )
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `batch job untags keys`() {
    batch("untag-keys", "draft-1", "web", "missing")
    assertStored(
      """
      BATCH_UNTAG_KEYS by user
        MOD KeyMeta(draft): tags [draft-1, draft-2, web] -> [draft-2] | data {} | relations [key=Key(draft)]
        MOD KeyMeta(stable): tags [web] -> [] | data {} | relations [key=Key(stable)]
        described by Key(draft): {name=draft} | relations []
        described by Key(stable): {name=stable} | relations []
      """,
    )
    assertApi(
      type = "BATCH_UNTAG_KEYS",
      counts = mapOf("KeyMeta" to 2),
      tagsParam = listOf("draft-1", "web", "missing"),
      tagChanges =
        listOf(
          "draft: [draft-1, draft-2, web] -> [draft-2]",
          "stable: [web] -> []",
        ),
    )
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `keys import tags new keys`() {
    performProjectAuthPost(
      "keys/import",
      mapOf("keys" to listOf(mapOf("name" to "imported", "tags" to listOf("web", "new")))),
    ).andIsOk
    assertStored(
      """
      IMPORT by user
        ADD Key(imported): isPlural null -> false, name null -> imported | data {} | relations []
        ADD KeyMeta(imported): tags [] -> [new, web] | data {} | relations [key=Key(imported)]
        described by Key(imported): {name=imported} | relations []
      """,
    )
    assertApi(
      type = "IMPORT",
      counts = mapOf("Key" to 1, "KeyMeta" to 1),
      tagChanges =
        listOf(
          "imported: [] -> [new, web]",
        ),
    )
  }

  private fun complex(vararg request: Pair<String, Any>) {
    performProjectAuthPut("tag-complex", mapOf(*request)).andIsOk
  }

  private fun batch(
    operation: String,
    vararg tags: String,
  ) {
    val keys = listOf(untagged, draft, stable)
    performProjectAuthPost(
      "start-batch-job/$operation",
      mapOf("keyIds" to keys.map { it.id }, "tags" to tags),
    ).andIsOk
    waitFor(pollTime = 100) { batchJobService.getAllByProjectId(project.id).all { it.status.completed } }
  }

  private fun assertStored(expected: String) {
    executeInNewTransaction { TagActivitySnapshot(entityManager, project.id).get() }
      .joinToString("\n")
      .assert
      .isEqualTo(expected.trimIndent())
  }

  /** Checks the newest activity in the list and its detail, the two requests behind the activity screen. */
  private fun assertApi(
    type: String,
    counts: Map<String, Int>?,
    tagChanges: List<String>,
    tagsParam: List<String>? = null,
  ) {
    val latest =
      getJson("activity")["_embedded"]["activities"].values().maxBy { it["revisionId"].asLong() }
    latest["type"].asString().assert.isEqualTo(type)
    latest["author"]["username"].asString().assert.isEqualTo("test_username")
    latest["counts"]
      .takeUnless { it.isNull }
      ?.properties()
      ?.associate { it.key to it.value.asInt() }
      .assert
      .isEqualTo(counts)
    latest["params"]
      .takeUnless { it.isNull }
      ?.get("tags")
      ?.values()
      ?.map { it.asString() }
      .assert
      .isEqualTo(tagsParam)

    val detail = getJson("activity/revisions/${latest["revisionId"].asLong()}/modified-entities")
    detail["_embedded"]["modifiedEntities"]
      .values()
      .filter { it["entityClass"].asString() == "KeyMeta" }
      .map {
        val tags = it["modifications"]["tags"]
        "${it["relations"]["key"]["data"]["name"].asString()}: ${tags["old"].names()} -> ${tags["new"].names()}"
      }.assert
      .containsExactlyInAnyOrder(*tagChanges.toTypedArray())
  }

  private fun JsonNode.names() = values().map { it.asString() }.sorted()

  private fun getJson(url: String): JsonNode =
    objectMapper.readTree(
      performProjectAuthGet(url)
        .andIsOk
        .andReturn()
        .response.contentAsString,
    )
}
