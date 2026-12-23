package io.tolgee.ee.mcp

import io.modelcontextprotocol.client.McpSyncClient
import io.tolgee.AbstractMcpTest
import io.tolgee.activity.data.ActivityType
import io.tolgee.constants.Feature
import io.tolgee.ee.component.PublicEnabledFeaturesProvider
import io.tolgee.model.UserAccount
import io.tolgee.model.enums.Scope
import io.tolgee.service.branching.BranchService
import io.tolgee.testing.assertions.Assertions.assertThat
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.data.domain.PageRequest
import tools.jackson.databind.JsonNode

class McpBranchToolsTest : AbstractMcpTest() {
  lateinit var data: McpPakTestData
  lateinit var client: McpSyncClient

  @Autowired
  lateinit var enabledFeaturesProvider: PublicEnabledFeaturesProvider

  @Autowired
  lateinit var branchService: BranchService

  @BeforeEach
  fun setup() {
    data = createTestDataWithPak()
    data.testData.projectBuilder.self.useBranching = true
    testDataService.saveTestData(data.testData.root)
    enabledFeaturesProvider.forceEnabled = setOf(Feature.BRANCHING)
    client = createMcpClientWithPak(data.apiKey.encodedKey!!)
  }

  @AfterEach
  fun tearDown() {
    enabledFeaturesProvider.forceEnabled = null
  }

  @Test
  fun `list_branches auto-resolves projectId from PAK`() {
    val json = callToolAndGetJson(client, "list_branches")
    assertThat(json["items"].isArray).isTrue()
    assertThat(json["totalItems"].asLong()).isGreaterThanOrEqualTo(1)
    val branchNames = (0 until json["items"].size()).map { json["items"][it]["name"].asString() }
    assertThat(branchNames).contains("main")
  }

  @Test
  fun `branch tools fail when branching feature is not enabled`() {
    enabledFeaturesProvider.forceEnabled = emptySet()
    assertToolFails(client, "list_branches", mapOf("projectId" to data.projectId), "feature_not_enabled")
  }

  @Test
  fun `branches are created from and deleted by a branch name, and searched literally`() {
    val created = callToolAndGetJson(client, "create_branch", mapOf("name" to "feat_x", "originBranch" to "main"))
    assertThat(created["name"].asString()).isEqualTo("feat_x")
    callToolAndGetJson(client, "create_branch", mapOf("name" to "feat-x", "originBranch" to "main"))

    fun found(search: String) =
      callToolAndGetJson(client, "list_branches", mapOf("search" to search))["items"].values().map {
        it["name"].asString()
      }
    assertThat(found("feat_x")).containsExactly("feat_x")
    assertThat(found("%")).isEmpty()

    assertThat(callToolAndGetJson(client, "delete_branch", mapOf("branch" to "feat_x"))["deleted"].asBoolean())
      .isTrue()
    assertThat(found("feat")).containsExactly("feat-x")
    assertToolFails(client, "create_branch", mapOf("name" to "no-origin"), "request_validation_error")
  }

  @Test
  fun `list_branches returns project branches`() {
    val json = callToolAndGetJson(client, "list_branches", mapOf("projectId" to data.projectId))
    assertThat(json["items"].isArray).isTrue()
    assertThat(json["totalItems"].asLong()).isGreaterThanOrEqualTo(1)
    val branchNames = (0 until json["items"].size()).map { json["items"][it]["name"].asString() }
    assertThat(branchNames).contains("main")
  }

  @Test
  fun `create_branch refuses an invalid branch name`() {
    val mainBranch = branchService.getDefaultBranch(data.projectId)!!
    assertToolFails(
      client,
      "create_branch",
      mapOf(
        "projectId" to data.projectId,
        "name" to "x",
        "originBranchId" to mainBranch.id,
      ),
      expectedError = "max_length",
    )
  }

  @Test
  fun `create_branch creates a new branch`() {
    val mainBranch = branchService.getDefaultBranch(data.projectId)!!

    val json =
      callToolAndGetJson(
        client,
        "create_branch",
        mapOf(
          "projectId" to data.projectId,
          "name" to "feature-branch",
          "originBranchId" to mainBranch.id,
        ),
      )
    assertThat(json["id"].asLong()).isGreaterThan(0)
    assertThat(json["name"].asString()).isEqualTo("feature-branch")
    assertThat(json["isDefault"].asBoolean()).isFalse()

    // Verify via service
    val branch = branchService.getActiveBranch(data.projectId, "feature-branch")
    assertThat(branch.name).isEqualTo("feature-branch")
    assertThat(branch.isDefault).isFalse()
  }

  @Test
  fun `delete_branch deletes a branch`() {
    val mainBranch = branchService.getDefaultBranch(data.projectId)!!

    // First create a branch to delete
    val created =
      callToolAndGetJson(
        client,
        "create_branch",
        mapOf(
          "projectId" to data.projectId,
          "name" to "to-delete",
          "originBranchId" to mainBranch.id,
        ),
      )
    val branchId = created["id"].asLong()

    // Verify it exists via service
    val allBefore = branchService.getBranches(data.projectId, PageRequest.of(0, 100))
    assertThat(allBefore.content.map { it.name }).contains("to-delete")

    // Delete it
    val json =
      callToolAndGetJson(
        client,
        "delete_branch",
        mapOf("projectId" to data.projectId, "branchName" to "to-delete"),
      )
    assertThat(json["deleted"].asBoolean()).isTrue()

    // Verify it's gone via service
    val allAfter = branchService.getBranches(data.projectId, PageRequest.of(0, 100))
    assertThat(allAfter.content.map { it.name }).doesNotContain("to-delete")
  }

  @Test
  fun `preview_branch_merge lists added, updated and deleted keys without merging them`() {
    createBranchWithAddedUpdatedAndDeletedKey()

    val preview = preview()

    assertThat(preview["targetBranch"].asString()).isEqualTo("main")
    assertThat(preview["addedKeys"].asInt()).isEqualTo(1)
    assertThat(preview["updatedKeys"].asInt()).isEqualTo(1)
    assertThat(preview["deletedKeys"].asInt()).isEqualTo(1)
    assertThat(preview["unresolvedConflicts"].asInt()).isZero()
    val changes = preview["items"].values().associateBy { it["keyName"].asString() }
    assertThat(changes.keys).containsExactlyInAnyOrder("shared", "added", "removed")
    assertChange(changes["added"]!!, "ADD", source = "Added text", target = null, merged = "Added text")
    assertChange(changes["shared"]!!, "UPDATE", source = "New text", target = "Old text", merged = "New text")
    assertChange(changes["removed"]!!, "DELETE", source = null, target = "Removed text", merged = null)
    assertThat(changes.values.map { it["resolution"].asString() }).containsOnly("SOURCE")
    assertThat(textOnMain("shared")).isEqualTo("Old text")
  }

  @Test
  fun `merge_branch applies the changes, keeps the branch and logs one merge activity`() {
    createBranchWithAddedUpdatedAndDeletedKey()

    val merged = callToolAndGetJson(client, "merge_branch", mapOf("branch" to "feature"))

    assertThat(merged["merged"].asBoolean()).isTrue()
    assertThat(merged["addedKeys"].asInt()).isEqualTo(1)
    assertThat(textOnMain("added")).isEqualTo("Added text")
    assertThat(textOnMain("shared")).isEqualTo("New text")
    assertToolFails(client, "get_key", mapOf("keyName" to "removed", "branch" to "main"), "key_not_found")
    assertThat(branchNames()).contains("feature")
    assertThat(mergeActivityCount()).isEqualTo(1)
  }

  @Test
  fun `a kept branch is merged again with only its new changes`() {
    createFeatureBranch()
    createKey("first", "First", "feature")
    assertToolSucceeds(client, "merge_branch", mapOf("branch" to "feature"))
    createKey("second", "Second", "feature")

    assertThat(preview()["items"].values().map { it["keyName"].asString() }).containsExactly("second")
    assertToolSucceeds(client, "merge_branch", mapOf("branch" to "feature"))

    assertThat(textOnMain("second")).isEqualTo("Second")
  }

  @Test
  fun `the preview shows that a text changed only in the target branch is kept`() {
    addGerman()
    createKey("key", mapOf("en" to "Old", "de" to "Alt"), "main")
    createFeatureBranch()
    setText("key", "New", "feature")
    assertToolSucceeds(
      client,
      "set_translation",
      mapOf("keyName" to "key", "translations" to mapOf("de" to "Neu"), "branch" to "main"),
    )

    val translations = preview()["items"][0]["translations"].values().associateBy { it["languageTag"].asString() }

    assertThat(translations["en"]!!["mergedText"].asString()).isEqualTo("New")
    assertThat(translations["de"]!!["sourceText"].asString()).isEqualTo("Alt")
    assertThat(translations["de"]!!["mergedText"].asString()).isEqualTo("Neu")
  }

  @Test
  fun `the preview hides languages the user may not view`() {
    addGerman()
    createFeatureBranch()
    createKey("added", mapOf("en" to "Added", "de" to "Neu"), "feature")
    val englishOnly = createClientOfUserViewingOnlyEnglish()

    val change = callToolAndGetJson(englishOnly, "preview_branch_merge", mapOf("branch" to "feature"))["items"][0]

    assertThat(change["translations"].values().map { it["languageTag"].asString() }).containsExactly("en")
  }

  @Test
  fun `a conflict of a key created in both branches takes the chosen side`() {
    createFeatureBranch()
    createKey("same", "Main text", "main")
    createKey("same", "Feature text", "feature")
    preview()
    resolve("SOURCE")

    assertToolSucceeds(client, "merge_branch", mapOf("branch" to "feature"))

    assertThat(textOnMain("same")).isEqualTo("Feature text")
  }

  @Test
  fun `a key created in both branches keeps the target text and gains new translations with TARGET`() {
    addGerman()
    createFeatureBranch()
    createKey("same", "Main text", "main")
    createKey("same", mapOf("en" to "Feature text", "de" to "Neu"), "feature")
    preview()
    resolve("TARGET")

    assertToolSucceeds(client, "merge_branch", mapOf("branch" to "feature"))

    assertThat(textOnMain("same")).isEqualTo("Main text")
    assertThat(textOnMain("same", "de")).isEqualTo("Neu")
  }

  @Test
  fun `an update reaches a target key that was deleted and created again`() {
    createKey("key", "Old", "main")
    createFeatureBranch()
    setText("key", "New", "feature")
    recreate("key", mapOf("en" to "Old"), "main")
    assertChange(preview()["items"][0], "UPDATE", source = "New", target = "Old", merged = "New")

    assertToolSucceeds(client, "merge_branch", mapOf("branch" to "feature"))

    assertThat(textOnMain("key")).isEqualTo("New")
  }

  @Test
  fun `a key created again in both branches keeps a text changed only in the target branch`() {
    addGerman()
    createKey("key", mapOf("en" to "Old", "de" to "Alt"), "main")
    createFeatureBranch()
    recreate("key", mapOf("en" to "New", "de" to "Alt"), "feature")
    recreate("key", mapOf("en" to "Old", "de" to "Neu"), "main")
    val translations = preview()["items"][0]["translations"].values().associateBy { it["languageTag"].asString() }
    assertThat(translations["de"]!!["mergedText"].asString()).isEqualTo("Neu")

    assertToolSucceeds(client, "merge_branch", mapOf("branch" to "feature"))

    assertThat(textOnMain("key")).isEqualTo("New")
    assertThat(textOnMain("key", "de")).isEqualTo("Neu")
  }

  @Test
  fun `a description and tags added in the branch to a key without any are merged`() {
    createKey("described", "Text", "main")
    createKey("tagged", "Text", "main")
    createFeatureBranch()
    updateKey("described", "newDescription" to "Title of the page")
    assertToolSucceeds(
      client,
      "tag_keys",
      mapOf("keyNames" to listOf("tagged"), "tags" to listOf("new"), "branch" to "feature"),
    )
    assertThat(preview()["updatedKeys"].asInt()).isEqualTo(2)

    assertToolSucceeds(client, "merge_branch", mapOf("branch" to "feature"))

    assertThat(keyOnMain("described")["description"].asString()).isEqualTo("Title of the page")
    assertThat(keyOnMain("tagged")["tags"].values().map { it.asString() }).containsExactly("new")
  }

  @Test
  fun `an added key keeps its character limit`() {
    createFeatureBranch()
    createKey("limited", "Text", "feature")
    updateKey("limited", "maxCharLimit" to 42)

    assertToolSucceeds(client, "merge_branch", mapOf("branch" to "feature"))

    assertThat(keyOnMain("limited")["maxCharLimit"].asInt()).isEqualTo(42)
  }

  @Test
  fun `a conflict resolved to SOURCE keeps a text changed only in the target branch`() {
    addGerman()
    createKey("key", mapOf("en" to "Old", "de" to "Alt"), "main")
    createFeatureBranch()
    setText("key", "Feature text", "feature")
    recreate("key", mapOf("en" to "Main text", "de" to "Neu"), "main")
    preview()
    resolve("SOURCE")

    assertToolSucceeds(client, "merge_branch", mapOf("branch" to "feature"))

    assertThat(textOnMain("key")).isEqualTo("Feature text")
    assertThat(textOnMain("key", "de")).isEqualTo("Neu")
  }

  @Test
  fun `resolve_branch_merge_conflicts refuses an empty list of ids and resolves nothing`() {
    createConflicts("first")
    preview()

    assertToolFails(
      client,
      "resolve_branch_merge_conflicts",
      mapOf("branch" to "feature", "resolution" to "SOURCE", "changeIds" to emptyList<Long>()),
      "between 1 and 50 IDs",
    )

    assertThat(preview()["unresolvedConflicts"].asInt()).isEqualTo(1)
  }

  @Test
  fun `resolve_branch_merge_conflicts refuses the id of a change that is not a conflict`() {
    createFeatureBranch()
    createKey("added", "Added text", "feature")
    val changeId = preview()["items"][0]["changeId"].asLong()

    assertToolFails(
      client,
      "resolve_branch_merge_conflicts",
      mapOf("branch" to "feature", "resolution" to "TARGET", "changeIds" to listOf(changeId)),
      "branch_merge_change_not_found",
    )
  }

  @Test
  fun `merge_branch works without a preview and deletes the branch when asked to`() {
    createFeatureBranch()
    createKey("added", "Added text", "feature")

    callToolAndGetJson(client, "merge_branch", mapOf("branch" to "feature", "deleteBranch" to true))

    assertThat(textOnMain("added")).isEqualTo("Added text")
    assertThat(branchNames()).doesNotContain("feature")
  }

  @Test
  fun `merge_branch refuses conflicts by key name and merges nothing`() {
    createConflicts("first", "second")

    val error = callToolAndGetError(client, "merge_branch", mapOf("branch" to "feature"))

    assertThat(error["code"].asString()).isEqualTo("branch_merge_conflicts_not_resolved")
    assertThat(error["params"].values().map { it["keyName"].asString() }).containsExactlyInAnyOrder("first", "second")
    assertThat(textOnMain("first")).isEqualTo("Main text")
  }

  @Test
  fun `conflicts are resolved one by one and all at once`() {
    createConflicts("first", "second")
    val conflicts = preview("type" to "CONFLICT")["items"].values()
    val first = conflicts.single { it["keyName"].asString() == "first" }
    assertChange(first, "CONFLICT", source = "Feature text", target = "Main text", merged = null)
    assertThat(first["resolution"].isNull).isTrue()

    val afterAll = resolve("TARGET")
    assertThat(afterAll["unresolvedConflicts"].asInt()).isZero()
    resolve("SOURCE", "changeIds" to listOf(first["changeId"].asLong()))
    val resolutions =
      preview()["items"].values().associate { it["keyName"].asString() to it["resolution"].asString() }
    assertThat(resolutions).isEqualTo(mapOf("first" to "SOURCE", "second" to "TARGET"))

    callToolAndGetJson(client, "merge_branch", mapOf("branch" to "feature"))

    assertThat(textOnMain("first")).isEqualTo("Feature text")
    assertThat(textOnMain("second")).isEqualTo("Main text")
  }

  @Test
  fun `resolving one conflict leaves the others unresolved`() {
    createConflicts("first", "second")
    val first = preview()["items"].values().single { it["keyName"].asString() == "first" }

    val resolved = resolve("SOURCE", "changeIds" to listOf(first["changeId"].asLong()))

    assertThat(resolved["unresolvedConflicts"].asInt()).isEqualTo(1)
    val error = callToolAndGetError(client, "merge_branch", mapOf("branch" to "feature"))
    assertThat(error["code"].asString()).isEqualTo("branch_merge_conflicts_not_resolved")
    assertThat(error["params"].values().map { it["keyName"].asString() }).containsExactly("second")
  }

  @Test
  fun `merge_branch refuses a preview that is out of date until it is previewed again`() {
    createFeatureBranch()
    createKey("a", "A", "feature")
    preview()
    createKey("b", "B", "feature")

    assertToolFails(client, "merge_branch", mapOf("branch" to "feature"), "branch_merge_revision_not_valid")

    assertThat(preview()["addedKeys"].asInt()).isEqualTo(2)
    assertToolSucceeds(client, "merge_branch", mapOf("branch" to "feature"))
    assertThat(textOnMain("b")).isEqualTo("B")
  }

  @Test
  fun `previewing again keeps the change ids, so pages can be read one after another`() {
    createFeatureBranch()
    createKey("a", "A", "feature")

    val first = preview()
    val second = preview()

    assertThat(second["items"][0]["changeId"].asLong()).isEqualTo(first["items"][0]["changeId"].asLong())
    assertThat(branchService.getBranchMerges(data.projectId, PageRequest.of(0, 10)).totalElements).isEqualTo(1)
  }

  @Test
  fun `merge tools need the branch management scope`() {
    createFeatureBranch()
    createKey("added", "Added text", "feature")
    preview()
    val limited =
      createClient(data.testData.user, Scope.projectAssignable - setOf(Scope.BRANCH_MANAGEMENT, Scope.ADMIN))

    mergeToolCalls("feature").forEach { (tool, arguments) ->
      assertToolFails(limited, tool, arguments, "operation_not_permitted")
    }
  }

  @Test
  fun `merge tools fail when the server does not offer branching`() {
    createFeatureBranch()
    enabledFeaturesProvider.forceEnabled = emptySet()

    mergeToolCalls("feature").forEach { (tool, arguments) ->
      assertToolFails(client, tool, arguments, "feature_not_enabled")
    }
  }

  @Test
  fun `merge tools refuse a branch that does not exist or has nothing to merge into`() {
    mergeToolCalls("missing").forEach { (tool, arguments) ->
      assertToolFails(client, tool, arguments, "branch_not_found")
    }
    assertToolFails(client, "merge_branch", mapOf("branch" to "main"), "origin_branch_not_found")
  }

  @Test
  fun `resolve_branch_merge_conflicts needs a preview first`() {
    createFeatureBranch()
    assertToolFails(
      client,
      "resolve_branch_merge_conflicts",
      mapOf("branch" to "feature", "resolution" to "SOURCE"),
      "branch_merge_not_found",
    )
  }

  private fun mergeToolCalls(branch: String) =
    listOf(
      "preview_branch_merge" to mapOf("branch" to branch),
      "resolve_branch_merge_conflicts" to mapOf("branch" to branch, "resolution" to "SOURCE"),
      "merge_branch" to mapOf("branch" to branch),
    )

  private fun addGerman() {
    assertToolSucceeds(client, "create_language", mapOf("name" to "German", "tag" to "de"))
  }

  private fun createClientOfUserViewingOnlyEnglish(): McpSyncClient {
    val scopes = setOf(Scope.BRANCH_MANAGEMENT, Scope.KEYS_VIEW, Scope.TRANSLATIONS_VIEW)
    val viewer =
      data.testData.root
        .addUserAccount { username = "english_viewer" }
        .self
    data.testData.projectBuilder.addPermission {
      project = data.testData.project
      user = viewer
      type = null
      this.scopes = scopes.toTypedArray()
      viewLanguages = mutableSetOf(data.testData.englishLanguage)
    }
    return createClient(viewer, scopes)
  }

  private fun createClient(
    user: UserAccount,
    scopes: Set<Scope>,
  ): McpSyncClient {
    val apiKey =
      data.testData.projectBuilder
        .addApiKey {
          key = "second_pak"
          scopesEnum = scopes.toMutableSet()
          userAccount = user
        }.self
    testDataService.saveTestData(data.testData.root)
    return createMcpClientWithPak(apiKey.encodedKey!!)
  }

  private fun createBranchWithAddedUpdatedAndDeletedKey() {
    createKey("shared", "Old text", "main")
    createKey("removed", "Removed text", "main")
    createFeatureBranch()
    createKey("added", "Added text", "feature")
    setText("shared", "New text", "feature")
    assertToolSucceeds(client, "delete_keys", mapOf("keyNames" to listOf("removed"), "branch" to "feature"))
  }

  private fun createConflicts(vararg keyNames: String) {
    keyNames.forEach { createKey(it, "Original text", "main") }
    createFeatureBranch()
    keyNames.forEach {
      setText(it, "Main text", "main")
      setText(it, "Feature text", "feature")
    }
  }

  private fun recreate(
    name: String,
    translations: Map<String, String>,
    branch: String,
  ) {
    assertToolSucceeds(client, "delete_keys", mapOf("keyNames" to listOf(name), "branch" to branch))
    createKey(name, translations, branch)
  }

  private fun createFeatureBranch() {
    assertToolSucceeds(client, "create_branch", mapOf("name" to "feature", "originBranch" to "main"))
  }

  private fun createKey(
    name: String,
    text: String,
    branch: String,
  ) = createKey(name, mapOf("en" to text), branch)

  private fun createKey(
    name: String,
    translations: Map<String, String>,
    branch: String,
  ) {
    val key = mapOf("name" to name, "translations" to translations)
    assertToolSucceeds(client, "create_keys", mapOf("keys" to listOf(key), "branch" to branch))
  }

  private fun setText(
    keyName: String,
    text: String,
    branch: String,
  ) {
    assertToolSucceeds(
      client,
      "set_translation",
      mapOf("keyName" to keyName, "translations" to mapOf("en" to text), "branch" to branch),
    )
  }

  private fun updateKey(
    name: String,
    change: Pair<String, Any>,
  ) = assertToolSucceeds(client, "update_key", mapOf("keyName" to name, "branch" to "feature", change))

  private fun keyOnMain(name: String) =
    callToolAndGetJson(client, "get_key", mapOf("keyName" to name, "branch" to "main"))

  private fun textOnMain(
    keyName: String,
    languageTag: String = "en",
  ): String =
    callToolAndGetJson(client, "get_translations", mapOf("keyName" to keyName, "branch" to "main"))
      .get("translations")
      .values()
      .single { it["languageTag"].asString() == languageTag }["text"]
      .asString()

  private fun branchNames() =
    callToolAndGetJson(client, "list_branches")["items"].values().map { it["name"].asString() }

  private fun preview(vararg arguments: Pair<String, Any?>) =
    callToolAndGetJson(client, "preview_branch_merge", mapOf("branch" to "feature", *arguments))

  private fun resolve(
    resolution: String,
    vararg arguments: Pair<String, Any?>,
  ) = callToolAndGetJson(
    client,
    "resolve_branch_merge_conflicts",
    mapOf("branch" to "feature", "resolution" to resolution, *arguments),
  )

  private fun assertChange(
    change: JsonNode,
    type: String,
    source: String?,
    target: String?,
    merged: String?,
  ) {
    assertThat(change["type"].asString()).isEqualTo(type)
    val translation = change["translations"].values().single()
    assertThat(translation["languageTag"].asString()).isEqualTo("en")
    assertThat(translation["sourceText"].stringOrNull()).isEqualTo(source)
    assertThat(translation["targetText"].stringOrNull()).isEqualTo(target)
    assertThat(translation["mergedText"].stringOrNull()).isEqualTo(merged)
  }

  private fun JsonNode.stringOrNull(): String? = takeUnless { it.isNull }?.asString()

  private fun mergeActivityCount(): Long =
    entityManager
      .createQuery(
        "select count(r) from ActivityRevision r where r.projectId = :projectId and r.type = :type",
        Long::class.javaObjectType,
      ).setParameter("projectId", data.projectId)
      .setParameter("type", ActivityType.BRANCH_MERGE)
      .singleResult
}
