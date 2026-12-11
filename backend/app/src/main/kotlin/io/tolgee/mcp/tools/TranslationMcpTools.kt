package io.tolgee.mcp.tools

import io.tolgee.api.v2.controllers.keys.KeyFacade
import io.tolgee.api.v2.controllers.translation.CreateOrUpdateTranslationsFacade
import io.tolgee.api.v2.controllers.translation.TranslationFacade
import io.tolgee.api.v2.controllers.translation.TranslationsController
import io.tolgee.dtos.request.translation.SetTranslationsWithKeyDto
import io.tolgee.mcp.McpRequestContext
import io.tolgee.mcp.McpToolsProvider
import io.tolgee.mcp.buildSpec
import io.tolgee.model.enums.TranslationState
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

  override fun register(registrar: McpToolRegistrar) {
    registrar.addTool(
      "get_translations",
      "Get translations",
      McpToolEffect.READ_ONLY,
      "Get translations for a specific key in a Tolgee project. Returns one entry for every project language " +
        "(or only the specified languages if provided) the credential may view; a language the key is not " +
        "translated in yet has text null and state UNTRANSLATED.",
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
      output =
        outputSchema {
          keyIdentity()
          objectArray("translations", "One entry per language") {
            translationFields()
            outdatedField()
          }
        },
    ) { request ->
      mcpRequestContext.executeAs(getTranslationsSpec, request.arguments.getProjectId()) {
        val key = keyFacade.get(request.arguments)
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
              translations.map { (languageTag, translation) ->
                mapOf(
                  "languageTag" to languageTag,
                  "text" to translation?.text,
                  "state" to (translation?.state ?: TranslationState.UNTRANSLATED).name,
                  "outdated" to (translation?.outdated ?: false),
                )
              },
          )
        textResult(objectMapper.writeValueAsString(result))
      }
    }

    registrar.addTool(
      "set_translation",
      "Set translation",
      McpToolEffect.IDEMPOTENT_WRITE,
      "Set or update translations for a key in one or more languages; the previous texts stay in the " +
        "translation history. The key must already exist: use create_keys to create it first.",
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
      output =
        outputSchema {
          keyIdentity()
          objectArray("translations", "The translations that were set") { translationFields() }
        },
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
          val key = keyFacade.get(dto.key, dto.namespace, dto.branch)
          val response = createOrUpdateTranslationsFacade.setTranslations(dto, key)
          val result =
            mapOf(
              "keyId" to response.keyId,
              "keyName" to response.keyName,
              "namespace" to key.namespace?.name,
              "translations" to
                response.translations.map { (tag, t) ->
                  mapOf("languageTag" to tag, "text" to t.text, "state" to t.state.name)
                },
            )
          textResult(objectMapper.writeValueAsString(result))
        }
      }
    }
  }
}
