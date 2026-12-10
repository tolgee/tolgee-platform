package io.tolgee.mcp.tools

import io.modelcontextprotocol.client.McpSyncClient
import io.tolgee.AbstractMcpTest
import io.tolgee.development.testDataBuilder.data.BaseTestData
import io.tolgee.fixtures.waitForNotThrowing
import io.tolgee.model.enums.Scope
import io.tolgee.model.key.KeyUsageContextItem
import io.tolgee.repository.KeysDistanceRepository
import io.tolgee.testing.assert
import io.tolgee.testing.assertions.Assertions.assertThat
import io.tolgee.util.executeInNewTransaction
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.transaction.PlatformTransactionManager

class McpKeyToolsTest : AbstractMcpTest() {
  lateinit var data: McpPakTestData
  lateinit var client: McpSyncClient

  @Autowired
  lateinit var transactionManager: PlatformTransactionManager

  @Autowired
  lateinit var keysDistanceRepository: KeysDistanceRepository

  @BeforeEach
  fun setup() {
    data = createTestDataWithPak()
    client = createMcpClientWithPak(data.apiKey.encodedKey!!)
  }

  @Test
  fun `list_keys auto-resolves projectId from PAK`() {
    keyService.create(data.testData.projectBuilder.self, "auto.key", null)

    val json = callToolAndGetJson(client, "list_keys")
    assertThat(json["items"].isArray).isTrue()
    assertThat(json["totalItems"].asLong()).isEqualTo(1)
  }

  @Test
  fun `list_keys returns empty for project with no keys`() {
    val json = callToolAndGetJson(client, "list_keys", mapOf("projectId" to data.projectId))
    assertThat(json["items"].isArray).isTrue()
    assertThat(json["items"].size()).isEqualTo(0)
    assertThat(json["totalItems"].asLong()).isEqualTo(0)
  }

  @Test
  fun `list_keys returns project keys`() {
    listOf("first.key", "second.key", "third.key").forEach { name ->
      keyService.create(data.testData.projectBuilder.self, name, null)
    }

    val json = callToolAndGetJson(client, "list_keys", mapOf("projectId" to data.projectId))
    assertThat(json["items"].isArray).isTrue()
    assertThat(json["totalItems"].asLong()).isEqualTo(3)
    assertThat(json["page"].asInt()).isEqualTo(0)
    assertThat(json["totalPages"].asInt()).isEqualTo(1)
    val keyNames = (0 until json["items"].size()).map { json["items"][it]["keyName"].asString() }
    assertThat(keyNames).containsExactlyInAnyOrder("first.key", "second.key", "third.key")
  }

  @Test
  fun `update_key refuses a blank new name`() {
    keyService.create(data.testData.projectBuilder.self, "old.key", null)

    assertToolFails(
      client,
      "update_key",
      mapOf(
        "projectId" to data.projectId,
        "keyName" to "old.key",
        "newName" to " ",
      ),
      expectedError = "must not be blank",
    )
  }

  @Test
  fun `update_key refuses a new namespace when the project does not use namespaces`() {
    keyService.create(data.testData.projectBuilder.self, "ns.key", null)

    assertToolFails(
      client,
      "update_key",
      mapOf(
        "projectId" to data.projectId,
        "keyName" to "ns.key",
        "newName" to "ns.key",
        "newNamespace" to "ns",
      ),
      expectedError = "namespace_cannot_be_used_when_feature_is_disabled",
    )
  }

  @Test
  fun `update_key treats a blank new namespace as no namespace`() {
    keyService.create(data.testData.projectBuilder.self, "blank.ns.key", null)

    val json =
      callToolAndGetJson(
        client,
        "update_key",
        mapOf(
          "projectId" to data.projectId,
          "keyName" to "blank.ns.key",
          "newName" to "blank.ns.key",
          "newNamespace" to "",
        ),
      )

    assertThat(json["namespace"].isNull).isTrue()
  }

  @Test
  fun `create_keys refuses a blank key name`() {
    assertToolFails(
      client,
      "create_keys",
      mapOf(
        "projectId" to data.projectId,
        "keys" to listOf(mapOf("name" to " ")),
      ),
      expectedError = "must not be blank",
    )
  }

  @Test
  fun `create_keys creates keys`() {
    val json =
      callToolAndGetJson(
        client,
        "create_keys",
        mapOf(
          "projectId" to data.projectId,
          "keys" to
            listOf(
              mapOf("name" to "home.welcome"),
              mapOf("name" to "home.subtitle", "translations" to mapOf("en" to "Welcome")),
            ),
        ),
      )
    assertThat(json["created"].asBoolean()).isTrue()
    assertThat(json["keyCount"].asInt()).isEqualTo(2)

    val keys = keyService.getAll(data.projectId)
    val keyNames = keys.map { it.name }
    assertThat(keyNames).contains("home.welcome", "home.subtitle")
  }

  @Test
  fun `search_keys finds created key`() {
    callTool(
      client,
      "create_keys",
      mapOf(
        "projectId" to data.projectId,
        "keys" to listOf(mapOf("name" to "search.target")),
      ),
    )
    val json =
      callToolAndGetJson(
        client,
        "search_keys",
        mapOf("projectId" to data.projectId, "query" to "search.target"),
      )
    assertThat(json["items"].isArray).isTrue()
    val keyNames = (0 until json["items"].size()).map { json["items"][it]["keyName"].asString() }
    assertThat(keyNames).contains("search.target")
  }

  @Test
  fun `get_key returns key details by name`() {
    callTool(
      client,
      "create_keys",
      mapOf(
        "projectId" to data.projectId,
        "keys" to listOf(mapOf("name" to "detail.key")),
      ),
    )

    val json =
      callToolAndGetJson(
        client,
        "get_key",
        mapOf("projectId" to data.projectId, "keyName" to "detail.key"),
      )
    assertThat(json["keyId"]).isNotNull()
    assertThat(json["keyName"].asString()).isEqualTo("detail.key")
  }

  @Test
  fun `update_key changes name by key name lookup`() {
    callTool(
      client,
      "create_keys",
      mapOf(
        "projectId" to data.projectId,
        "keys" to listOf(mapOf("name" to "old.name")),
      ),
    )

    val json =
      callToolAndGetJson(
        client,
        "update_key",
        mapOf(
          "projectId" to data.projectId,
          "keyName" to "old.name",
          "newName" to "new.name",
        ),
      )
    assertThat(json["name"].asString()).isEqualTo("new.name")

    val key = keyService.find(data.projectId, "new.name", null)
    assertThat(key).isNotNull()
    assertThat(key!!.name).isEqualTo("new.name")
  }

  @Test
  fun `delete_keys deletes keys by name`() {
    callTool(
      client,
      "create_keys",
      mapOf(
        "projectId" to data.projectId,
        "keys" to
          listOf(
            mapOf("name" to "delete.one"),
            mapOf("name" to "delete.two"),
            mapOf("name" to "keep.me"),
          ),
      ),
    )

    val json =
      callToolAndGetJson(
        client,
        "delete_keys",
        mapOf(
          "projectId" to data.projectId,
          "keyNames" to listOf("delete.one", "delete.two"),
        ),
      )
    assertThat(json["deleted"].asBoolean()).isTrue()
    assertThat(json["keyCount"].asInt()).isEqualTo(2)

    assertThat(keyService.find(data.projectId, "delete.one", null)).isNull()
    assertThat(keyService.find(data.projectId, "delete.two", null)).isNull()
    assertThat(keyService.find(data.projectId, "keep.me", null)).isNotNull()
  }

  @Test
  fun `delete_keys moves keys to trash instead of hard-deleting them`() {
    callTool(
      client,
      "create_keys",
      mapOf(
        "projectId" to data.projectId,
        "keys" to listOf(mapOf("name" to "trash.me")),
      ),
    )
    val keyId = keyService.find(data.projectId, "trash.me", null)!!.id

    callTool(
      client,
      "delete_keys",
      mapOf("projectId" to data.projectId, "keyNames" to listOf("trash.me")),
    )

    val deleted = keyService.findOptional(keyId)
    assertThat(deleted.isPresent).isTrue()
    assertThat(deleted.get().deletedAt).isNotNull()
  }

  @Test
  fun `delete_keys returns error for non-existent key`() {
    val result =
      callTool(
        client,
        "delete_keys",
        mapOf(
          "projectId" to data.projectId,
          "keyNames" to listOf("does.not.exist"),
        ),
      )
    assertThat(result.isError).isTrue()
  }

  @Test
  fun `create_keys stores structured custom metadata on the key`() {
    val custom =
      mapOf(
        "reactComponent" to "SignUpButton",
        "primary" to true,
        "order" to 3,
        "aliases" to listOf("signup", "register"),
        "props" to mapOf("variant" to "filled"),
      )

    callTool(
      client,
      "create_keys",
      mapOf(
        "projectId" to data.projectId,
        "keys" to listOf(mapOf("name" to "custom.key", "custom" to custom)),
      ),
    )

    executeInNewTransaction(transactionManager) {
      val key = keyService.find(data.projectId, "custom.key", null)
      assertThat(key).isNotNull()
      assertThat(key!!.keyMeta?.custom).isEqualTo(custom)
    }
  }

  @Test
  fun `create_keys rejects oversized custom values`() {
    val oversized = "x".repeat(6000)

    assertToolFails(
      client,
      "create_keys",
      mapOf(
        "projectId" to data.projectId,
        "keys" to listOf(mapOf("name" to "toobig.key", "custom" to mapOf("blob" to oversized))),
      ),
      expectedError = "custom_values_json_too_long",
    )

    assertThat(keyService.find(data.projectId, "toobig.key", null)).isNull()
  }

  @Test
  fun `create_keys does not overwrite custom on an already-existing key`() {
    callTool(
      client,
      "create_keys",
      mapOf(
        "projectId" to data.projectId,
        "keys" to listOf(mapOf("name" to "keep.custom", "custom" to mapOf("owner" to "first"))),
      ),
    )

    callTool(
      client,
      "create_keys",
      mapOf(
        "projectId" to data.projectId,
        "keys" to listOf(mapOf("name" to "keep.custom", "custom" to mapOf("owner" to "second"))),
      ),
    )

    executeInNewTransaction(transactionManager) {
      val key = keyService.find(data.projectId, "keep.custom", null)
      assertThat(key).isNotNull()
      assertThat(key!!.keyMeta?.custom).isEqualTo(mapOf("owner" to "first"))
    }
  }

  @Test
  fun `create_keys stores comments and code references on the key`() {
    callTool(
      client,
      "create_keys",
      mapOf(
        "projectId" to data.projectId,
        "keys" to
          listOf(
            mapOf(
              "name" to "meta.key",
              "comments" to listOf("Shown in the hero", "Reviewed by design"),
              "codeReferences" to
                listOf(
                  mapOf("path" to "src/Header.tsx", "line" to 42),
                  mapOf("path" to "src/Footer.tsx"),
                ),
            ),
          ),
      ),
    )

    executeInNewTransaction(transactionManager) {
      val key = keyService.find(data.projectId, "meta.key", null)
      assertThat(key).isNotNull()
      val meta = key!!.keyMeta
      assertThat(meta).isNotNull()
      assertThat(meta!!.comments.map { it.text })
        .containsExactlyInAnyOrder("Shown in the hero", "Reviewed by design")
      val refs = meta.codeReferences.associate { it.path to it.line }
      assertThat(refs).containsEntry("src/Header.tsx", 42L)
      assertThat(refs).containsEntry("src/Footer.tsx", null)
    }
  }

  @Test
  fun `create_keys stores related-key big meta for translation context`() {
    callTool(
      client,
      "create_keys",
      mapOf(
        "projectId" to data.projectId,
        "keys" to listOf(mapOf("name" to "rel.one"), mapOf("name" to "rel.two")),
        "relatedKeysInOrder" to
          listOf(
            listOf(
              mapOf("keyName" to "rel.one"),
              mapOf("keyName" to "rel.two"),
            ),
          ),
      ),
    )

    val key1 = keyService.find(data.projectId, "rel.one", null)!!
    waitForNotThrowing(timeout = 5000, pollTime = 100) {
      assertThat(keysDistanceRepository.getCloseKeys(key1.id)).isNotEmpty()
    }
  }

  @Test
  fun `create_keys without TRANSLATIONS_EDIT scope rejects relatedKeysInOrder and creates no keys`() {
    val restricted =
      createTestDataWithPak(
        scopes = setOf(Scope.KEYS_CREATE),
        pakKey = "no_translations_edit_pak_key",
        base = BaseTestData("no_translations_edit_user", "no_translations_edit_project"),
      )
    val restrictedClient = createMcpClientWithPak(restricted.apiKey.encodedKey!!)

    assertToolFails(
      restrictedClient,
      "create_keys",
      mapOf(
        "projectId" to restricted.projectId,
        "keys" to listOf(mapOf("name" to "rel.key")),
        "relatedKeysInOrder" to listOf(listOf(mapOf("keyName" to "rel.key"))),
      ),
      expectedError = "operation_not_permitted",
    )

    assertThat(keyService.find(restricted.projectId, "rel.key", null)).isNull()
  }

  @Test
  fun `create_keys does not update comments or code references on an existing key`() {
    callTool(
      client,
      "create_keys",
      mapOf(
        "projectId" to data.projectId,
        "keys" to
          listOf(
            mapOf(
              "name" to "keep.meta",
              "comments" to listOf("first comment"),
              "codeReferences" to listOf(mapOf("path" to "src/First.tsx", "line" to 1)),
            ),
          ),
      ),
    )

    callTool(
      client,
      "create_keys",
      mapOf(
        "projectId" to data.projectId,
        "keys" to
          listOf(
            mapOf(
              "name" to "keep.meta",
              "comments" to listOf("second comment"),
              "codeReferences" to listOf(mapOf("path" to "src/Second.tsx", "line" to 2)),
            ),
          ),
      ),
    )

    executeInNewTransaction(transactionManager) {
      val key = keyService.find(data.projectId, "keep.meta", null)!!
      assertThat(key.keyMeta!!.comments.map { it.text }).containsExactly("first comment")
      assertThat(key.keyMeta!!.codeReferences.map { it.path }).containsExactly("src/First.tsx")
    }
  }

  @Test
  fun `create_keys refuses a namespace when the project does not use namespaces`() {
    assertToolFails(
      client,
      "create_keys",
      mapOf("projectId" to data.projectId, "keys" to listOf(mapOf("name" to "ns.key", "namespace" to "ns"))),
      expectedError = "namespace_cannot_be_used_when_feature_is_disabled",
    )
    assertToolFails(
      client,
      "create_keys",
      mapOf("projectId" to data.projectId, "namespace" to "ns", "keys" to listOf(mapOf("name" to "ns.key"))),
      expectedError = "namespace_cannot_be_used_when_feature_is_disabled",
    )
  }

  @Test
  fun `create_keys stores big meta using the default namespace for related keys`() {
    enableNamespaces(data.projectId)
    callTool(
      client,
      "create_keys",
      mapOf(
        "projectId" to data.projectId,
        "namespace" to "ui",
        "keys" to listOf(mapOf("name" to "ns.rel.one"), mapOf("name" to "ns.rel.two")),
        "relatedKeysInOrder" to
          listOf(
            listOf(
              mapOf("keyName" to "ns.rel.one"),
              mapOf("keyName" to "ns.rel.two"),
            ),
          ),
      ),
    )

    val key1 = keyService.find(data.projectId, "ns.rel.one", "ui")!!
    waitForNotThrowing(timeout = 5000, pollTime = 100) {
      assertThat(keysDistanceRepository.getCloseKeys(key1.id)).isNotEmpty()
    }
  }

  @Test
  fun `create_keys rejects an over-long code reference path and creates no keys`() {
    val longPath = "src/" + "x".repeat(400)

    assertToolFails(
      client,
      "create_keys",
      mapOf(
        "projectId" to data.projectId,
        "keys" to listOf(mapOf("name" to "longpath.key", "codeReferences" to listOf(mapOf("path" to longPath)))),
      ),
      expectedError = "codeReferences",
    )

    assertThat(keyService.find(data.projectId, "longpath.key", null)).isNull()
  }

  @Test
  fun `create_keys rejects an over-long comment and creates no keys`() {
    assertToolFails(
      client,
      "create_keys",
      mapOf(
        "projectId" to data.projectId,
        "keys" to listOf(mapOf("name" to "longcomment.key", "comments" to listOf("x".repeat(2001)))),
      ),
      expectedError = "key_comment_too_long",
    )

    assertThat(keyService.find(data.projectId, "longcomment.key", null)).isNull()
  }

  @Test
  fun `create_keys skips blank comments and code references`() {
    callTool(
      client,
      "create_keys",
      mapOf(
        "projectId" to data.projectId,
        "keys" to
          listOf(
            mapOf(
              "name" to "blank.meta.key",
              "comments" to listOf("  "),
              "codeReferences" to listOf(mapOf("path" to "")),
            ),
          ),
      ),
    )

    executeInNewTransaction(transactionManager) {
      val key = keyService.find(data.projectId, "blank.meta.key", null)!!
      assertThat(key.keyMeta?.comments ?: emptyList()).isEmpty()
      assertThat(key.keyMeta?.codeReferences ?: emptyList()).isEmpty()
    }
  }

  @Test
  fun `create_keys rolls back the whole batch when one key is invalid`() {
    assertToolFails(
      client,
      "create_keys",
      mapOf(
        "projectId" to data.projectId,
        "keys" to
          listOf(
            mapOf("name" to "good.key"),
            mapOf("name" to "bad.key", "comments" to listOf("x".repeat(2001))),
          ),
      ),
      expectedError = "key_comment_too_long",
    )

    assertThat(keyService.find(data.projectId, "good.key", null)).isNull()
    assertThat(keyService.find(data.projectId, "bad.key", null)).isNull()
  }

  @Test
  fun `create_keys stores big meta for related keys with an explicit namespace`() {
    enableNamespaces(data.projectId)
    callTool(
      client,
      "create_keys",
      mapOf(
        "projectId" to data.projectId,
        "keys" to
          listOf(
            mapOf("name" to "comp.one", "namespace" to "comp"),
            mapOf("name" to "comp.two", "namespace" to "comp"),
          ),
        "relatedKeysInOrder" to
          listOf(
            listOf(
              mapOf("keyName" to "comp.one", "namespace" to "comp"),
              mapOf("keyName" to "comp.two", "namespace" to "comp"),
            ),
          ),
      ),
    )

    val key1 = keyService.find(data.projectId, "comp.one", "comp")!!
    waitForNotThrowing(timeout = 5000, pollTime = 100) {
      assertThat(keysDistanceRepository.getCloseKeys(key1.id)).isNotEmpty()
    }
  }

  @Test
  fun `create_keys relates keys only within their own group`() {
    callTool(
      client,
      "create_keys",
      mapOf(
        "projectId" to data.projectId,
        "keys" to
          listOf(
            mapOf("name" to "cart.title"),
            mapOf("name" to "cart.total"),
            mapOf("name" to "profile.title"),
            mapOf("name" to "profile.email"),
          ),
        "relatedKeysInOrder" to
          listOf(
            listOf(mapOf("keyName" to "cart.title"), mapOf("keyName" to "cart.total")),
            listOf(mapOf("keyName" to "profile.title"), mapOf("keyName" to "profile.email")),
          ),
      ),
    )

    val cartTitle = keyService.find(data.projectId, "cart.title", null)!!
    val cartTotal = keyService.find(data.projectId, "cart.total", null)!!
    val profileTitle = keyService.find(data.projectId, "profile.title", null)!!
    val profileEmail = keyService.find(data.projectId, "profile.email", null)!!
    waitForNotThrowing(timeout = 5000, pollTime = 100) {
      keysDistanceRepository.getCloseKeys(cartTitle.id).assert.containsExactly(cartTotal.id)
      keysDistanceRepository.getCloseKeys(profileTitle.id).assert.containsExactly(profileEmail.id)
    }
  }

  @Test
  fun `create_keys stores usage context and get_key returns it`() {
    callTool(
      client,
      "create_keys",
      mapOf(
        "projectId" to data.projectId,
        "keys" to
          listOf(
            mapOf(
              "name" to "checkout.total",
              "usageContext" to
                listOf(
                  mapOf("component" to "CheckoutSummary", "description" to "Order total box on the last step"),
                  mapOf("component" to "ReceiptEmail"),
                ),
            ),
          ),
      ),
    )

    val json =
      callToolAndGetJson(client, "get_key", mapOf("projectId" to data.projectId, "keyName" to "checkout.total"))
    val items = json["usageContext"]
    val usageContext =
      (0 until items.size()).map { items[it]["component"].asString() to items[it]["description"].asString() }
    assertThat(usageContext).containsExactly(
      "CheckoutSummary" to "Order total box on the last step",
      "ReceiptEmail" to "",
    )
  }

  @Test
  fun `create_keys rejects usage context without a component and creates no keys`() {
    assertToolFails(
      client,
      "create_keys",
      mapOf(
        "projectId" to data.projectId,
        "keys" to
          listOf(mapOf("name" to "blank.component", "usageContext" to listOf(mapOf("component" to " ")))),
      ),
      expectedError = "must not be blank",
    )

    keyService.find(data.projectId, "blank.component", null).assert.isNull()
  }

  @Test
  fun `create_keys rejects more usage context entries than allowed`() {
    val tooMany = (0..KeyUsageContextItem.MAX_ITEMS).map { mapOf("component" to "Component$it") }

    assertToolFails(
      client,
      "create_keys",
      mapOf("projectId" to data.projectId, "keys" to listOf(mapOf("name" to "too.many", "usageContext" to tooMany))),
      expectedError = "usageContext",
    )

    keyService.find(data.projectId, "too.many", null).assert.isNull()
  }

  @Test
  fun `update_key keeps description and usage context that are left out`() {
    createKeyWithContext("keep.key", description = "Original description", usedIn = "Header" to "Top bar")

    callTool(
      client,
      "update_key",
      mapOf("projectId" to data.projectId, "keyName" to "keep.key", "newName" to "kept.key"),
    )

    val meta = keyMetaOf("kept.key")
    meta.description.assert.isEqualTo("Original description")
    meta.usageContext.assert.containsExactly(KeyUsageContextItem("Header", "Top bar"))
  }

  @Test
  fun `update_key replaces and clears usage context`() {
    createKeyWithContext("replace.key", description = "Original description", usedIn = "Header" to "Top bar")

    callTool(
      client,
      "update_key",
      mapOf(
        "projectId" to data.projectId,
        "keyName" to "replace.key",
        "newName" to "replace.key",
        "usageContext" to listOf(mapOf("component" to "Footer", "description" to "Bottom bar")),
      ),
    )
    keyMetaOf("replace.key").usageContext.assert.containsExactly(KeyUsageContextItem("Footer", "Bottom bar"))

    callTool(
      client,
      "update_key",
      mapOf(
        "projectId" to data.projectId,
        "keyName" to "replace.key",
        "newName" to "replace.key",
        "usageContext" to emptyList<Any>(),
      ),
    )
    keyMetaOf("replace.key").usageContext.assert.isNull()
  }

  private fun createKeyWithContext(
    name: String,
    description: String,
    usedIn: Pair<String, String>,
  ) {
    callTool(
      client,
      "create_keys",
      mapOf(
        "projectId" to data.projectId,
        "keys" to
          listOf(
            mapOf(
              "name" to name,
              "description" to description,
              "usageContext" to listOf(mapOf("component" to usedIn.first, "description" to usedIn.second)),
            ),
          ),
      ),
    )
  }

  private fun keyMetaOf(name: String) =
    executeInNewTransaction(transactionManager) {
      keyService.find(data.projectId, name, null)!!.keyMeta!!
    }

  @Test
  fun `update_key keeps the namespace when newNamespace is left out`() {
    enableNamespaces(data.projectId)
    createKeys(mapOf("name" to "ns.kept", "namespace" to "ns"))

    callTool(
      client,
      "update_key",
      mapOf("keyName" to "ns.kept", "keyNamespace" to "ns", "newName" to "ns.kept", "newDescription" to "changed"),
    )

    val json = callToolAndGetJson(client, "get_key", mapOf("keyName" to "ns.kept", "namespace" to "ns"))
    assertThat(json["namespace"].asString()).isEqualTo("ns")
    assertThat(json["description"].asString()).isEqualTo("changed")
  }

  @Test
  fun `create_keys reports which keys were created and which were skipped`() {
    createKeys(mapOf("name" to "existing.key"))

    val json = createKeys(mapOf("name" to "existing.key"), mapOf("name" to "fresh.key"))

    assertThat(json["keyCount"].asInt()).isEqualTo(1)
    assertThat(json["createdKeys"][0]["name"].asString()).isEqualTo("fresh.key")
    assertThat(json["skippedExistingKeys"][0]["name"].asString()).isEqualTo("existing.key")

    val again = createKeys(mapOf("name" to "existing.key"))
    assertThat(again["created"].asBoolean()).isFalse()
  }

  @Test
  fun `get_key returns code references, comments, custom data, plural setting and character limit`() {
    createKeys(
      mapOf(
        "name" to "full.key",
        "custom" to mapOf("owner" to "checkout"),
        "comments" to listOf("Shown in the cart"),
        "codeReferences" to listOf(mapOf("path" to "src/Cart.tsx", "line" to 12)),
      ),
    )

    val json = callToolAndGetJson(client, "get_key", mapOf("keyName" to "full.key"))

    assertThat(json["codeReferences"][0]["path"].asString()).isEqualTo("src/Cart.tsx")
    assertThat(json["codeReferences"][0]["line"].asInt()).isEqualTo(12)
    assertThat(json["comments"][0].asString()).isEqualTo("Shown in the cart")
    assertThat(json["custom"]["owner"].asString()).isEqualTo("checkout")
    assertThat(json["isPlural"].asBoolean()).isFalse()
    assertThat(json["maxCharLimit"].isNull).isTrue()
  }

  @Test
  fun `update_key changes custom data, plural setting and character limit and keeps what is left out`() {
    createKeys(mapOf("name" to "edit.key", "description" to "kept", "custom" to mapOf("a" to "1")))

    callTool(
      client,
      "update_key",
      mapOf(
        "keyName" to "edit.key",
        "newName" to "edit.key",
        "custom" to mapOf("b" to "2"),
        "isPlural" to true,
        "pluralArgName" to "count",
        "maxCharLimit" to 40,
      ),
    )

    val json = callToolAndGetJson(client, "get_key", mapOf("keyName" to "edit.key"))
    assertThat(json["custom"]["b"].asString()).isEqualTo("2")
    assertThat(json["isPlural"].asBoolean()).isTrue()
    assertThat(json["pluralArgName"].asString()).isEqualTo("count")
    assertThat(json["maxCharLimit"].asInt()).isEqualTo(40)
    assertThat(json["description"].asString()).isEqualTo("kept")

    callTool(client, "update_key", mapOf("keyName" to "edit.key", "newName" to "edit.key", "maxCharLimit" to 0))
    val cleared = callToolAndGetJson(client, "get_key", mapOf("keyName" to "edit.key"))
    assertThat(cleared["maxCharLimit"].isNull).isTrue()
    assertThat(cleared["isPlural"].asBoolean()).isTrue()
  }

  @Test
  fun `restore_key brings a deleted key back`() {
    createKeys(mapOf("name" to "trashed.key", "translations" to mapOf("en" to "Hello")))
    callTool(client, "delete_keys", mapOf("keyNames" to listOf("trashed.key")))
    expectToolFailure { callTool(client, "get_key", mapOf("keyName" to "trashed.key")) }

    val restored = callToolAndGetJson(client, "restore_key", mapOf("keyName" to "trashed.key"))

    assertThat(restored["restored"].asBoolean()).isTrue()
    val translations = callToolAndGetJson(client, "get_translations", mapOf("keyName" to "trashed.key"))
    assertThat(translations["translations"][0]["text"].asString()).isEqualTo("Hello")
  }

  @Test
  fun `restore_key fails for a key that is not in the trash`() {
    assertToolFails(client, "restore_key", mapOf("keyName" to "never.existed"), expectedError = "key_not_found")
  }

  @Test
  fun `set_key_disabled_languages replaces the disabled languages`() {
    createKeys(mapOf("name" to "legal.key"))

    val disabled =
      callToolAndGetJson(
        client,
        "set_key_disabled_languages",
        mapOf("keyName" to "legal.key", "languageTags" to listOf("en")),
      )
    assertThat(disabled["disabledLanguages"][0].asString()).isEqualTo("en")

    val enabled =
      callToolAndGetJson(
        client,
        "set_key_disabled_languages",
        mapOf("keyName" to "legal.key", "languageTags" to emptyList<String>()),
      )
    assertThat(enabled["disabledLanguages"].size()).isEqualTo(0)

    assertToolFails(
      client,
      "set_key_disabled_languages",
      mapOf("keyName" to "legal.key", "languageTags" to listOf("xx")),
      expectedError = "language_not_found",
    )
  }

  private fun createKeys(vararg keys: Map<String, Any?>) =
    callToolAndGetJson(client, "create_keys", mapOf("projectId" to data.projectId, "keys" to keys.toList()))
}
