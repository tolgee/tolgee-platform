package io.tolgee.mcp.tools

import io.modelcontextprotocol.spec.McpSchema.CallToolResult
import io.tolgee.api.v2.controllers.keys.KeyFacade
import io.tolgee.api.v2.controllers.translation.CreateOrUpdateTranslationsFacade
import io.tolgee.api.v2.controllers.translation.TranslationFacade
import io.tolgee.api.v2.controllers.translation.TranslationsController
import io.tolgee.constants.Message
import io.tolgee.dtos.request.translation.GetTranslationsParams
import io.tolgee.dtos.request.translation.SetTranslationsWithKeyDto
import io.tolgee.exceptions.BadRequestException
import io.tolgee.mcp.McpRequestContext
import io.tolgee.mcp.McpToolsProvider
import io.tolgee.mcp.buildSpec
import io.tolgee.model.enums.AssignableTranslationState
import io.tolgee.service.translation.TranslationFindReplaceService
import io.tolgee.util.executeInNewTransaction
import org.springframework.stereotype.Component
import org.springframework.transaction.PlatformTransactionManager
import tools.jackson.databind.ObjectMapper

@Component
class TranslationMcpTools(
  private val mcpRequestContext: McpRequestContext,
  private val keyFacade: KeyFacade,
  private val translationFacade: TranslationFacade,
  private val createOrUpdateTranslationsFacade: CreateOrUpdateTranslationsFacade,
  private val objectMapper: ObjectMapper,
  private val transactionManager: PlatformTransactionManager,
) : McpToolsProvider {
  private val getTranslationsSpec = buildSpec(TranslationsController::getAllTranslations, "get_translations")
  private val setTranslationsSpec = buildSpec(TranslationsController::setTranslations, "set_translation")
  private val showTranslationsSpec = buildSpec(TranslationsController::getTranslations, "show_translations")
  private val findAndReplaceSpec = buildSpec(TranslationsController::getTranslations, "find_and_replace")
  private val setTranslationStateSpec =
    buildSpec(TranslationsController::setTranslationState, "set_translation_state")

  override fun register(registrar: McpToolRegistrar) {
    registrar.addTool(
      "find_and_replace",
      "Find and replace",
      McpToolEffect.READ_ONLY,
      "Find a plain text in the translations of one language and show the user the matches in the chat, where " +
        "they choose the keys to replace it in. Changes nothing itself. Returns the number of matching translations.",
      toolSchema {
        number("projectId", "ID of the project", required = true)
        string("languageTag", "Tag of the one language to search in (e.g. 'de')", required = true)
        string("find", "Text to find, matched as a plain substring", required = true)
        string("replace", "Text to replace it with, can be empty", required = true)
        boolean("caseSensitive", "Optional: match the case exactly (default false)")
      },
      spec = findAndReplaceSpec,
      assistantOnly = true,
    ) { request ->
      val arguments = request.arguments
      mcpRequestContext.executeAs(findAndReplaceSpec, arguments.requireLong("projectId")) {
        if (arguments.requireString("replace").length > TranslationFindReplaceService.MAX_REPLACE_LENGTH) {
          throw BadRequestException(Message.REQUEST_VALIDATION_ERROR, listOf("replace"))
        }
        val count =
          translationFacade.countFindReplaceMatches(
            arguments.requireString("languageTag"),
            arguments.requireString("find"),
            arguments["caseSensitive"] == true,
          )
        val plural =
          when (count) {
            1L -> ""
            else -> "s"
          }
        textResult(
          "$count matching translation$plural. " +
            "The user sees the matches in the chat and chooses which to replace. Nothing was changed yet.",
        )
      }
    }

    registrar.addTool(
      "show_translations",
      "Show translations",
      McpToolEffect.READ_ONLY,
      "Show the user an editable list of the project's translations in the chat, filtered like the " +
        "translations view. Returns the total count and up to $SHOWN_KEYS matching keys.",
      toolSchema {
        number("projectId", "ID of the project", required = true)
        string("search", "Optional: text to search for in key names and translations")
        stringArray(
          "languages",
          "Optional: language tags to show (e.g. ['en', 'de']). If omitted, the languages the user sees " +
            "in the translations view.",
        )
        stringArray("filterTag", "Optional: show only keys with any of these tags")
        stringArray(
          "filterNamespace",
          "Optional: show only keys in any of these namespaces. An empty string is the default namespace.",
        )
      },
      spec = showTranslationsSpec,
      assistantOnly = true,
    ) { request ->
      val arguments = request.arguments
      mcpRequestContext.executeAs(showTranslationsSpec, arguments.requireLong("projectId")) {
        executeInNewTransaction(transactionManager) { showTranslations(arguments) }
      }
    }

    registrar.addTool(
      "get_translations",
      "Get translations",
      McpToolEffect.READ_ONLY,
      "Get translations for a specific key in a Tolgee project. Returns translations in all project languages, or only the specified languages if provided.",
      toolSchema {
        projectId()
        string("keyName", "The translation key name", required = true)
        string("namespace", "Optional: namespace of the key")
        string("branch", "Optional: branch name")
        stringArray(
          "languages",
          "Optional: language tags to filter by (e.g. ['en', 'de']). If omitted, returns all languages.",
        )
      },
      spec = getTranslationsSpec,
    ) { request ->
      mcpRequestContext.executeAs(getTranslationsSpec, request.arguments.getProjectId()) {
        val key =
          keyFacade.find(
            name = request.arguments.requireString("keyName"),
            namespace = request.arguments.getString("namespace"),
            branch = request.arguments.getString("branch"),
          )

        if (key == null) {
          errorResult("Key not found")
        } else {
          val translations =
            translationFacade.getKeyTranslations(
              key,
              request.arguments.getStringList("languages")?.toSet(),
            )
          val result =
            mapOf(
              "keyId" to key.id,
              "keyName" to key.name,
              "namespace" to key.namespace?.name,
              "translations" to
                translations.map { t ->
                  mapOf(
                    "languageTag" to t.language.tag,
                    "text" to t.text,
                    "state" to t.state.name,
                  )
                },
            )
          textResult(objectMapper.writeValueAsString(result))
        }
      }
    }

    registrar.addTool(
      "set_translation",
      "Set translation",
      McpToolEffect.DESTRUCTIVE,
      "Set or update translations for a key in one or more languages. The key must already exist — use create_keys to create it first.",
      toolSchema {
        projectId()
        string("keyName", "The translation key name", required = true)
        string("namespace", "Optional: namespace of the key")
        stringMap(
          "translations",
          "Translations as {languageTag: text} map (e.g. {\"en\": \"Hello\", \"de\": \"Hallo\"})",
          required = true,
        )
        string("branch", "Optional: branch name")
      },
      spec = setTranslationsSpec,
    ) { request ->
      mcpRequestContext.executeAs(setTranslationsSpec, request.arguments.getProjectId()) {
        val dto =
          SetTranslationsWithKeyDto(
            key = request.arguments.requireString("keyName"),
            namespace = request.arguments.getString("namespace"),
            translations = request.arguments.requireStringMap("translations"),
            branch = request.arguments.getString("branch"),
          )

        executeInNewTransaction(transactionManager) {
          val key =
            keyFacade.find(
              name = dto.key,
              namespace = dto.namespace,
              branch = dto.branch,
            )

          if (key != null) {
            val response = createOrUpdateTranslationsFacade.setTranslations(dto, key)
            val result =
              mapOf(
                "keyId" to response.keyId,
                "keyName" to response.keyName,
                "translations" to
                  response.translations.map { (tag, t) ->
                    mapOf("languageTag" to tag, "text" to t.text, "state" to t.state.name)
                  },
              )
            textResult(objectMapper.writeValueAsString(result))
          } else {
            errorResult("Key '${dto.key}' not found. Use create_keys to create it first.")
          }
        }
      }
    }

    registrar.addTool(
      "set_translation_state",
      "Set translation state",
      McpToolEffect.ADDITIVE,
      "Set the state of the translations of many keys in the given languages to REVIEWED or TRANSLATED. " +
        "At most $MAX_STATE_KEYS keys per call. Translations that do not exist or are empty are skipped.",
      toolSchema {
        projectId()
        keyRefs("Keys whose translations to change")
        stringArray("languages", "Tags of the languages to change (e.g. ['de', 'fr'])", required = true)
        string("state", "The new state: REVIEWED or TRANSLATED", required = true)
      },
      spec = setTranslationStateSpec,
    ) { request ->
      mcpRequestContext.executeAs(setTranslationStateSpec, request.arguments.getProjectId()) {
        executeInNewTransaction(transactionManager) { setTranslationState(request.arguments) }
      }
    }
  }

  private fun setTranslationState(arguments: Map<String, Any?>): CallToolResult {
    val keyRefs = arguments.requireKeyRefs()
    if (keyRefs.size > MAX_STATE_KEYS) return errorResult("At most $MAX_STATE_KEYS keys per call, got ${keyRefs.size}")
    val languages = arguments.requireStringList("languages")
    if (languages.isEmpty()) return errorResult("Give at least one language")
    val state =
      AssignableTranslationState.entries.find { it.name == arguments.requireString("state") }
        ?: return errorResult("state must be REVIEWED or TRANSLATED")
    val (found, notFound) = keyFacade.resolveKeys(keyRefs)
    if (notFound.isNotEmpty()) return errorResult("Keys not found: ${notFound.joinToString(", ")}")
    val keys = found.distinctBy { it.id }
    val set = translationFacade.setStates(keys, languages, state)
    val result =
      mapOf(
        "state" to state.name,
        "set" to set,
        "skippedWithoutTranslation" to keys.size * languages.toSet().size - set,
      )
    return textResult(objectMapper.writeValueAsString(result))
  }

  private fun showTranslations(arguments: Map<String, Any?>): CallToolResult {
    val params =
      GetTranslationsParams().apply {
        search = arguments.getString("search")
        languages = arguments.getStringList("languages")?.toSet()
        filterTag = arguments.getStringList("filterTag")
        filterNamespace = arguments.getStringList("filterNamespace")
      }
    translationFacade.findUnknownViewFilterValues(params)?.let { return errorResult(it) }
    val page = translationFacade.getViewData(params, SHOWN_KEYS)
    val result =
      mapOf(
        "total" to page.totalElements,
        "keys" to
          page.content.map { key ->
            mapOf(
              "keyName" to key.keyName,
              "namespace" to key.keyNamespace,
              "translations" to key.translations.mapValues { (_, it) -> it.text?.take(MAX_TEXT_LENGTH) },
            )
          },
      )
    return textResult(
      objectMapper.writeValueAsString(result) + "\nThe user sees these as an editable list in the chat.",
    )
  }

  companion object {
    private const val SHOWN_KEYS = 20
    private const val MAX_STATE_KEYS = 1000
    private const val MAX_TEXT_LENGTH = 200
  }
}
