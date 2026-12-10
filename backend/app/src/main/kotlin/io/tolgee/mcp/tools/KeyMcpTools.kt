package io.tolgee.mcp.tools

import io.tolgee.api.v2.controllers.TagsFacade
import io.tolgee.api.v2.controllers.keys.KeyController
import io.tolgee.api.v2.controllers.keys.KeyFacade
import io.tolgee.api.v2.controllers.keys.KeyTrashController
import io.tolgee.dtos.request.key.ComplexEditKeyDto
import io.tolgee.dtos.request.translation.ImportKeysDto
import io.tolgee.dtos.request.translation.ImportKeysItemDto
import io.tolgee.dtos.request.translation.KeyCodeReferenceRequest
import io.tolgee.mcp.McpRequestContext
import io.tolgee.mcp.McpToolsProvider
import io.tolgee.mcp.buildSpec
import io.tolgee.model.key.Key
import io.tolgee.util.executeInNewTransaction
import io.tolgee.util.getSafeNamespace
import org.springframework.data.domain.PageRequest
import org.springframework.stereotype.Component
import org.springframework.transaction.PlatformTransactionManager
import tools.jackson.databind.ObjectMapper

@Component
class KeyMcpTools(
  private val mcpRequestContext: McpRequestContext,
  private val keyFacade: KeyFacade,
  private val tagsFacade: TagsFacade,
  private val objectMapper: ObjectMapper,
  private val transactionManager: PlatformTransactionManager,
) : McpToolsProvider {
  private val listKeysSpec = buildSpec(KeyController::getAll, "list_keys")
  private val searchKeysSpec = buildSpec(KeyController::searchForKey, "search_keys")
  private val createKeysSpec =
    buildSpec(
      KeyController::class.java,
      "importKeys",
      "create_keys",
      ImportKeysDto::class.java,
      String::class.java,
    )
  private val editKeySpec = buildSpec(KeyController::edit, "update_key")
  private val getKeySpec = buildSpec(KeyController::get, "get_key")
  private val setDisabledLanguagesSpec =
    buildSpec(KeyController::setDisabledLanguages, "set_key_disabled_languages")
  private val restoreKeySpec = buildSpec(KeyTrashController::restore, "restore_key")
  private val deleteKeysSpec =
    buildSpec(
      KeyController::class.java,
      "delete",
      "delete_keys",
      Set::class.java,
    )

  override fun register(registrar: McpToolRegistrar) {
    registrar.addTool(
      "list_keys",
      "List keys",
      McpToolEffect.READ_ONLY,
      "List translation keys in a Tolgee project, each with its tags. " +
        "Returns up to 100 keys per page. Use search_keys to find specific keys by name or translation text.",
      toolSchema {
        projectId()
        string("tag", "Optional: only keys that have this tag")
        string("branch", "Optional: branch name")
        number("page", "Optional: page number (0-based, default 0)")
      },
      spec = listKeysSpec,
    ) { request ->
      mcpRequestContext.executeAs(listKeysSpec, request.arguments.getProjectId()) {
        val pageNum = request.arguments.getInt("page") ?: 0
        val page =
          keyFacade.getPaged(
            request.arguments.getString("branch"),
            PageRequest.of(pageNum, 100),
            tag = request.arguments.getString("tag"),
          )
        val tagsByKeyId = tagsFacade.getTagNamesByKeyId(page.content.map { it.id })
        val result =
          pagedResponse(page) { key ->
            mapOf(
              "keyId" to key.id,
              "keyName" to key.name,
              "keyNamespace" to key.namespace,
              "tags" to tagsByKeyId[key.id].orEmpty(),
            )
          }
        textResult(objectMapper.writeValueAsString(result))
      }
    }

    registrar.addTool(
      "search_keys",
      "Search keys",
      McpToolEffect.READ_ONLY,
      "Search for translation keys in a Tolgee project by name or translation text. " +
        "Returns up to 50 matching keys per page, each with its tags. " +
        "Note: namespace filtering is not yet supported; filter results client-side if needed.",
      toolSchema {
        projectId()
        string("query", "Search query (matches key name or translation text)", required = true)
        string("languageTag", "Optional: language tag to search translations in")
        string("tag", "Optional: only keys that have this tag")
        string("branch", "Optional: branch name")
        number("page", "Optional: page number (0-based, default 0)")
      },
      spec = searchKeysSpec,
    ) { request ->
      mcpRequestContext.executeAs(searchKeysSpec, request.arguments.getProjectId()) {
        executeInNewTransaction(transactionManager) {
          val pageNum = request.arguments.getInt("page") ?: 0
          val results =
            keyFacade.searchKeys(
              search = request.arguments.requireString("query"),
              languageTag = request.arguments.getString("languageTag"),
              branch = request.arguments.getString("branch"),
              pageable = PageRequest.of(pageNum, 50),
              tag = request.arguments.getString("tag"),
            )
          val tagsByKeyId = tagsFacade.getTagNamesByKeyId(results.content.map { it.id })
          val result =
            pagedResponse(results) { r ->
              mapOf(
                "keyId" to r.id,
                "keyName" to r.name,
                "keyNamespace" to r.namespace,
                "baseTranslation" to r.baseTranslation,
                "translation" to r.translation,
                "tags" to tagsByKeyId[r.id].orEmpty(),
              )
            }
          textResult(objectMapper.writeValueAsString(result))
        }
      }
    }

    registrar.addTool(
      "create_keys",
      "Create keys",
      McpToolEffect.ADDITIVE,
      "Create translation keys in a Tolgee project with optional translations, tags, metadata and screenshots. " +
        "Provide as much context (description, usage context, code references, related keys, screenshots) " +
        "as you can in this call: " +
        "auto-translation (if configured) runs right after creation and won't be redone if you add context later. " +
        "Keys that already exist are skipped and listed in skippedExistingKeys: their translations, tags, " +
        "description, usage context, custom metadata, comments and code references are not updated, " +
        "but any screenshots passed for them are still attached. " +
        "Use update_key and set_translation to modify existing keys. " +
        "To attach screenshots, first obtain an uploadedImageId via get_image_upload_url (recommended) " +
        "or upload_image, then reference it in the screenshots field here.",
      toolSchema {
        projectId()
        objectArray("keys", "List of keys to create", required = true) {
          string("name", "Key name (e.g. 'home.welcome_message')", required = true)
          string("namespace", "Optional: namespace for the key (overrides top-level namespace)")
          stringMap("translations", "Optional: translations as {languageTag: text} map")
          stringArray("tags", "Optional: tags to assign to the key")
          string("description", "Optional: description / developer context for the key")
          usageContextField(
            "Optional but recommended: where the key is used. List the UI components that show this text and " +
              "what the text is for in each. The AI translator reads it; human translators usually cannot read the code.",
          )
          objectField("custom", "Optional: arbitrary structured metadata stored on the key")
          stringArray("comments", "Optional: comments to attach to the key")
          objectArray("codeReferences", "Optional: where the key is used in source code") {
            string("path", "File path (e.g. 'src/components/Header.tsx')", required = true)
            number("line", "Optional: line number")
          }
          screenshotsField(
            "Optional: screenshots to associate (get an uploadedImageId via get_image_upload_url first)",
          )
        }
        arrayOfObjectArrays(
          "relatedKeysInOrder",
          "Optional: groups of keys that appear together, each group an array of keys in the order they appear " +
            "(e.g. one group per screen or component), so auto-translation uses the translations of the other " +
            "keys in a group as context. Keys in different groups are not related to each other. " +
            "Reference keys created in this call or existing ones.",
        ) {
          string("keyName", "Key name", required = true)
          string("namespace", "Optional: key namespace")
        }
        string("namespace", "Optional: default namespace for all keys (individual keys can override)")
        string("branch", "Optional: branch name")
      },
      spec = createKeysSpec,
    ) { request ->
      mcpRequestContext.executeAs(createKeysSpec, request.arguments.getProjectId()) {
        val branch = request.arguments.getString("branch")
        val defaultNamespace = request.arguments.getString("namespace")
        val rawKeys = request.arguments.requireList("keys")
        val keys =
          rawKeys.map { k ->
            ImportKeysItemDto(
              name = k.requireString("name"),
              namespace = k.getString("namespace") ?: defaultNamespace,
              translations = k.getStringMap("translations") ?: emptyMap(),
              tags = k.getStringList("tags"),
              description = k.getString("description"),
              custom = k.getObjectMap("custom"),
              comments = k.getStringList("comments"),
              codeReferences =
                k.getList("codeReferences")?.map { ref ->
                  KeyCodeReferenceRequest(path = ref.requireString("path"), line = ref.getLong("line"))
                },
              screenshots = k.getList("screenshots")?.let(::parseScreenshotDtos),
              usageContext = k.getList("usageContext")?.let(::parseUsageContext),
            )
          }

        val relatedKeysInOrder =
          request.arguments
            .getListOfLists("relatedKeysInOrder")
            ?.map { parseRelatedKeysInOrder(it, branch, defaultNamespace) }

        val created =
          keyFacade
            .importKeys(ImportKeysDto(keys, relatedKeysInOrder), branch)
            .map { keyRef(it.name, it.namespace?.name) }
        val result =
          mapOf(
            "created" to created.isNotEmpty(),
            "keyCount" to created.size,
            "createdKeys" to created,
            "skippedExistingKeys" to
              keys.map { keyRef(it.name, getSafeNamespace(it.namespace)) }.distinct() - created.toSet(),
          )
        textResult(objectMapper.writeValueAsString(result))
      }
    }

    registrar.addTool(
      "get_key",
      "Get key",
      McpToolEffect.READ_ONLY,
      "Get a translation key's metadata by its name: namespace, description, usage context, tags, code " +
        "references, comments, custom metadata, plural settings and character limit. " +
        "To get the key's translations, use get_translations; for screenshots, get_key_screenshots.",
      toolSchema {
        projectId()
        string("keyName", "The translation key name", required = true)
        string("namespace", "Optional: namespace of the key")
        string("branch", "Optional: branch name")
      },
      spec = getKeySpec,
    ) { request ->
      mcpRequestContext.executeAs(getKeySpec, request.arguments.getProjectId()) {
        executeInNewTransaction(transactionManager) {
          val key =
            keyFacade.find(
              name = request.arguments.requireString("keyName"),
              namespace = request.arguments.getString("namespace"),
              branch = request.arguments.getString("branch"),
            )
          if (key == null) {
            errorResult("Key not found")
          } else {
            val result =
              mapOf(
                "keyId" to key.id,
                "keyName" to key.name,
                "namespace" to key.namespace?.name,
                "description" to key.keyMeta?.description,
                "usageContext" to key.keyMeta?.usageContext,
                "tags" to
                  key.keyMeta
                    ?.tags
                    ?.map { it.name }
                    ?.sorted()
                    .orEmpty(),
                "codeReferences" to
                  key.keyMeta
                    ?.codeReferences
                    ?.map { mapOf("path" to it.path, "line" to it.line) }
                    .orEmpty(),
                "comments" to
                  key.keyMeta
                    ?.comments
                    ?.map { it.text }
                    .orEmpty(),
                "custom" to key.keyMeta?.custom,
                "isPlural" to key.isPlural,
                "pluralArgName" to key.pluralArgName,
                "maxCharLimit" to key.maxCharLimit,
              )
            textResult(objectMapper.writeValueAsString(result))
          }
        }
      }
    }

    registrar.addTool(
      "update_key",
      "Update key",
      McpToolEffect.DESTRUCTIVE,
      "Update an existing translation key's name, namespace, description, usage context, custom metadata, " +
        "plural setting or character limit. Anything left out keeps its current value.",
      toolSchema {
        projectId()
        string("keyName", "Current key name (used to find the key)", required = true)
        string("keyNamespace", "Optional: current namespace of the key (used to find the key)")
        string("keyBranch", "Optional: branch name (used to find the key, for branching projects)")
        string("newName", "New key name (provide the current name if unchanged)", required = true)
        string("newNamespace", "Optional: new namespace for the key; an empty string moves it to no namespace")
        string("newDescription", "Optional: new description for the key")
        usageContextField(
          "Optional: replaces where the key is used (UI components and what the text is for in each). " +
            "Pass an empty array to clear it.",
        )
        objectField("custom", "Optional: replaces the custom metadata stored on the key")
        boolean(
          "isPlural",
          "Optional: whether the key is a plural. Fails if turning it off would lose plural forms.",
        )
        string(
          "pluralArgName",
          "Optional: name of the plural argument (e.g. 'count'); applied only with isPlural: true",
        )
        number("maxCharLimit", "Optional: maximum number of characters of a translation; 0 removes the limit")
      },
      spec = editKeySpec,
    ) { request ->
      mcpRequestContext.executeAs(editKeySpec, request.arguments.getProjectId()) {
        val args = request.arguments
        val (keyId, dto) =
          executeInNewTransaction(transactionManager) {
            val key =
              keyFacade.find(
                name = args.requireString("keyName"),
                namespace = args.getString("keyNamespace"),
                branch = args.getString("keyBranch"),
              ) ?: return@executeInNewTransaction null
            key.id to
              ComplexEditKeyDto(
                name = args.requireString("newName"),
                namespace = newNamespace(args, key),
                description = args.getString("newDescription") ?: key.keyMeta?.description,
                usageContext = args.getList("usageContext")?.let(::parseUsageContext),
                custom = args.getObjectMap("custom"),
                isPlural = args.getBoolean("isPlural"),
                pluralArgName = args.getString("pluralArgName"),
                warnOnDataLoss = true,
                maxCharLimit = args.getInt("maxCharLimit"),
                branch = key.branch?.name,
              )
          } ?: return@executeAs errorResult("Key not found")
        val updated = keyFacade.complexEdit(keyId, dto)
        val result =
          mapOf(
            "id" to updated.id,
            "name" to updated.name,
            "namespace" to updated.namespace,
          )
        textResult(objectMapper.writeValueAsString(result))
      }
    }

    registrar.addTool(
      "set_key_disabled_languages",
      "Set key disabled languages",
      McpToolEffect.DESTRUCTIVE,
      "Set the languages in which a key is disabled (not translated and not exported), replacing the " +
        "current set. Pass an empty array to enable the key in all languages. " +
        "Disabling a language clears the key's translation in it.",
      toolSchema {
        projectId()
        string("keyName", "Translation key name", required = true)
        stringArray("languageTags", "Tags of the languages to disable the key in", required = true)
        string("namespace", "Optional: namespace of the key")
        string("branch", "Optional: branch name")
      },
      spec = setDisabledLanguagesSpec,
    ) { request ->
      mcpRequestContext.executeAs(setDisabledLanguagesSpec, request.arguments.getProjectId()) {
        val key =
          keyFacade.find(
            name = request.arguments.requireString("keyName"),
            namespace = request.arguments.getString("namespace"),
            branch = request.arguments.getString("branch"),
          ) ?: return@executeAs errorResult("Key not found")
        val disabled = keyFacade.setDisabledLanguages(key.id, request.arguments.requireStringList("languageTags"))
        textResult(objectMapper.writeValueAsString(mapOf("disabledLanguages" to disabled)))
      }
    }

    registrar.addTool(
      "restore_key",
      "Restore deleted key",
      McpToolEffect.ADDITIVE,
      "Restore a deleted translation key from the trash, with its translations. " +
        "If the key was deleted more than once, the most recently deleted one is restored.",
      toolSchema {
        projectId()
        string("keyName", "Name of the deleted key", required = true)
        string("namespace", "Optional: namespace of the key")
        string("branch", "Optional: branch name")
      },
      spec = restoreKeySpec,
    ) { request ->
      mcpRequestContext.executeAs(restoreKeySpec, request.arguments.getProjectId()) {
        val key =
          keyFacade.restore(
            request.arguments.requireString("keyName"),
            request.arguments.getString("namespace"),
            request.arguments.getString("branch"),
          )
        textResult(objectMapper.writeValueAsString(mapOf("restored" to true, "keyId" to key.id)))
      }
    }

    registrar.addTool(
      "delete_keys",
      "Delete keys",
      McpToolEffect.DESTRUCTIVE,
      "Delete translation keys from a Tolgee project.",
      toolSchema {
        projectId()
        stringArray("keyNames", "Names of the keys to delete", required = true)
        string("namespace", "Optional: namespace of the keys")
        string("branch", "Optional: branch name")
      },
      spec = deleteKeysSpec,
    ) { request ->
      mcpRequestContext.executeAs(deleteKeysSpec, request.arguments.getProjectId()) {
        val keyNames = request.arguments.requireStringList("keyNames")
        val namespace = request.arguments.getString("namespace")
        val branch = request.arguments.getString("branch")

        executeInNewTransaction(transactionManager) {
          val (keys, notFound) = keyFacade.resolveKeysByName(keyNames, namespace, branch)
          if (notFound.isNotEmpty()) {
            errorResult("Keys not found: ${notFound.joinToString(", ")}")
          } else {
            keyFacade.delete(keys.map { it.id }.toSet())
            textResult(
              objectMapper.writeValueAsString(
                mapOf("deleted" to true, "keyCount" to keys.size),
              ),
            )
          }
        }
      }
    }
  }

  private fun newNamespace(
    args: Map<String, Any?>,
    key: Key,
  ): String? {
    if (!args.containsKey("newNamespace")) return key.namespace?.name
    return getSafeNamespace(args.getString("newNamespace"))
  }

  private fun keyRef(
    name: String,
    namespace: String?,
  ) = mapOf("name" to name, "namespace" to namespace)
}
