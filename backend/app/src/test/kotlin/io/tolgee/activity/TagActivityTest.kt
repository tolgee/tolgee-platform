package io.tolgee.activity

import io.tolgee.ProjectAuthControllerTest
import io.tolgee.batch.BatchJobService
import io.tolgee.development.testDataBuilder.data.TagActivityTestData
import io.tolgee.fixtures.andIsOk
import io.tolgee.fixtures.waitFor
import io.tolgee.model.key.Key
import io.tolgee.service.key.TagService
import io.tolgee.testing.annotations.ProjectJWTAuthTestMethod
import io.tolgee.testing.assert
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import tools.jackson.databind.JsonNode

class TagActivityTest : ProjectAuthControllerTest("/v2/projects/") {
  @Autowired
  lateinit var batchJobService: BatchJobService

  private lateinit var testData: TagActivityTestData

  @BeforeEach
  fun setup() {
    testData = TagActivityTestData()
    projectSupplier = { testData.projectBuilder.self }
  }

  @AfterEach
  fun clean() {
    testDataService.cleanTestData(testData.root)
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `complex operation tags filtered and other keys`() {
    saveAndPrepare()
    performComplexTagOperation(
      "filterKeys" to
        listOf(
          mapOf("id" to testData.draft.id),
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
    assertLatestActivityInApi(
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
    saveAndPrepare()
    performComplexTagOperation(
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
    assertLatestActivityInApi(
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
  fun `complex operation removes a tag that is both added and removed`() {
    saveAndPrepare()
    performComplexTagOperation(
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
    assertLatestActivityInApi(
      type = "COMPLEX_TAG_OPERATION",
      counts = mapOf("KeyMeta" to 1),
      tagChanges =
        listOf(
          "draft: [draft-1, draft-2, web] -> [draft-1, draft-2]",
        ),
    )
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `complex operation stores only keys it changes`() {
    saveAndPrepare()
    performComplexTagOperation(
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
    assertLatestActivityInApi(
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
    saveAndPrepare()
    performComplexTagOperation("filterTag" to listOf("web"), "tagFiltered" to listOf("web"))
    performComplexTagOperation("filterTag" to listOf("web"), "untagFiltered" to listOf("missing"))
    assertStored("")
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `single key is tagged and untagged`() {
    saveAndPrepare()
    val webTagId = tagService.find(project, "web")!!.id
    performProjectAuthPut("keys/${testData.untagged.id}/tags", mapOf("name" to "new")).andIsOk
    performProjectAuthPut("keys/${testData.draft.id}/tags", mapOf("name" to "new")).andIsOk
    performProjectAuthDelete("keys/${testData.draft.id}/tags/$webTagId").andIsOk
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
    assertLatestActivityInApi(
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
  fun `tagging a key with a tag it already has stores nothing`() {
    saveAndPrepare()
    performProjectAuthPut("keys/${testData.draft.id}/tags", mapOf("name" to "web")).andIsOk
    assertStored("")
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `complex operation without a branch parameter stores the default branch of the key`() {
    testData.enableBranchingWithKeyOnMain()
    saveAndPrepare()
    performComplexTagOperation(
      "filterKeys" to listOf(mapOf("name" to "on main")),
      "tagFiltered" to listOf("new"),
      "untagFiltered" to listOf("draft-*"),
    )
    assertStored(
      """
      COMPLEX_TAG_OPERATION by user
        MOD KeyMeta(on main): tags [draft-1] -> [new] | data {} | relations [key=Key(on main)] | Branch(main)
        described by Key(on main): {name=on main} | relations []
      """,
    )
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `complex operation stores one activity for more keys than fit in a batch`() {
    val moreThanOneBatch = TagService.COMPLEX_TAG_BATCH_SIZE + 1
    testData.addKeysTaggedMany(moreThanOneBatch)
    saveAndPrepare()
    // autovacuum may have analyzed the tables before the keys were committed; planned as empty, the query can take minutes
    executeInNewTransaction {
      entityManager.createNativeQuery("analyze key, key_meta, key_meta_tags, tag").executeUpdate()
    }
    performComplexTagOperation(
      "filterTag" to listOf("many"),
      "tagFiltered" to listOf("new"),
      "untagFiltered" to listOf("many"),
    )
    val names = (1..moreThanOneBatch).map { "many $it" }
    executeInNewTransaction { TagActivitySnapshot(entityManager, project.id).get() }
      .assert
      .isEqualTo(
        listOf("COMPLEX_TAG_OPERATION by user") +
          names.map { "  MOD KeyMeta($it): tags [many] -> [new] | data {} | relations [key=Key($it)]" }.sorted() +
          names.map { "  described by Key($it): {name=$it} | relations []" }.sorted(),
      )
    tagService.find(project, "many").assert.isNull()
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `batch job tags keys`() {
    saveAndPrepare()
    runBatchJob(
      "tag-keys",
      keys = listOf(testData.untagged, testData.draft, testData.stable),
      tags = listOf("web", "new"),
    )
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
    assertLatestActivityInApi(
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
    saveAndPrepare()
    runBatchJob(
      "untag-keys",
      keys = listOf(testData.untagged, testData.draft, testData.stable),
      tags = listOf("draft-1", "web", "missing"),
    )
    assertStored(
      """
      BATCH_UNTAG_KEYS by user
        MOD KeyMeta(draft): tags [draft-1, draft-2, web] -> [draft-2] | data {} | relations [key=Key(draft)]
        MOD KeyMeta(stable): tags [web] -> [] | data {} | relations [key=Key(stable)]
        described by Key(draft): {name=draft} | relations []
        described by Key(stable): {name=stable} | relations []
      """,
    )
    assertLatestActivityInApi(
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
    saveAndPrepare()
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
    assertLatestActivityInApi(
      type = "IMPORT",
      counts = mapOf("Key" to 1, "KeyMeta" to 1),
      tagChanges =
        listOf(
          "imported: [] -> [new, web]",
        ),
    )
  }

  private fun saveAndPrepare() {
    testDataService.saveTestData(testData.root)
    userAccount = testData.user
  }

  private fun performComplexTagOperation(vararg request: Pair<String, Any>) {
    performProjectAuthPut("tag-complex", mapOf(*request)).andIsOk
  }

  private fun runBatchJob(
    operation: String,
    keys: List<Key>,
    tags: List<String>,
  ) {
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

  private fun assertLatestActivityInApi(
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
