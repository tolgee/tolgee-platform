package io.tolgee.mcp.tools

import io.tolgee.api.v2.controllers.LanguagesFacade
import io.tolgee.api.v2.controllers.V2LanguagesController
import io.tolgee.dtos.request.LanguageRequest
import io.tolgee.mcp.McpRequestContext
import io.tolgee.mcp.McpToolsProvider
import io.tolgee.mcp.buildSpec
import org.springframework.data.domain.PageRequest
import org.springframework.data.domain.Sort
import org.springframework.stereotype.Component

@Component
class LanguageMcpTools(
  private val mcpRequestContext: McpRequestContext,
  private val languagesFacade: LanguagesFacade,
) : McpToolsProvider {
  private val listLanguagesSpec = buildSpec(V2LanguagesController::getAll, "list_languages")
  private val createLanguageSpec = buildSpec(V2LanguagesController::createLanguage, "create_language")

  override fun register(registrar: McpToolRegistrar) {
    registrar.addTool(
      "list_languages",
      "List languages",
      McpToolEffect.READ_ONLY,
      "List all languages configured for a Tolgee project. Returns up to 1000 results per page.",
      toolSchema {
        projectId()
        number("page", "Optional: page number (0-based, default 0)")
      },
      spec = listLanguagesSpec,
    ) { request ->
      mcpRequestContext.executeAs(listLanguagesSpec, request.arguments.getProjectId()) {
        val pageNum = request.arguments.getInt("page") ?: 0
        val languages =
          languagesFacade.getPaged(
            PageRequest.of(pageNum, 1000, Sort.by("tag")),
            null,
          )
        pagedResponse(languages) { lang ->
          ListedLanguage(
            LanguageResult(lang.id, lang.name, lang.tag, lang.originalName, lang.flagEmoji),
            base = lang.base,
          )
        }
      }
    }

    registrar.addTool(
      "create_language",
      "Create language",
      McpToolEffect.WRITE,
      "Add a new language to a Tolgee project. Existing keys start untranslated in it: " +
        "fill it with set_translation or machine_translate.",
      toolSchema {
        projectId()
        string("name", "Language display name (e.g. 'German')", required = true)
        string("tag", "Language tag / IETF BCP 47 code (e.g. 'de')", required = true)
        string("originalName", "Native name of the language (e.g. 'Deutsch'). Defaults to the value of 'name'.")
        string("flagEmoji", "Flag emoji for this language")
      },
      spec = createLanguageSpec,
    ) { request ->
      mcpRequestContext.executeAs(createLanguageSpec, request.arguments.getProjectId()) {
        val dto =
          LanguageRequest(
            name = request.arguments.requireString("name"),
            tag = request.arguments.requireString("tag"),
            originalName = request.arguments.getString("originalName") ?: request.arguments.requireString("name"),
            flagEmoji = request.arguments.getString("flagEmoji"),
          )
        val language = languagesFacade.createLanguage(dto)
        LanguageResult(language.id, language.name, language.tag, language.originalName, language.flagEmoji)
      }
    }
  }
}
