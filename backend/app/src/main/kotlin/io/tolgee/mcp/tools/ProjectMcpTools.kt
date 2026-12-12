package io.tolgee.mcp.tools

import io.tolgee.api.v2.controllers.ProjectStatsController
import io.tolgee.api.v2.controllers.ProjectStatsFacade
import io.tolgee.api.v2.controllers.project.ProjectsController
import io.tolgee.api.v2.controllers.project.ProjectsFacade
import io.tolgee.dtos.request.LanguageRequest
import io.tolgee.dtos.request.project.CreateProjectRequest
import io.tolgee.mcp.McpRequestContext
import io.tolgee.mcp.McpToolsProvider
import io.tolgee.mcp.buildSpec
import io.tolgee.model.enums.SuggestionsMode
import io.tolgee.model.enums.TranslationProtection
import io.tolgee.util.executeInNewTransaction
import org.springframework.data.domain.PageRequest
import org.springframework.stereotype.Component
import org.springframework.transaction.PlatformTransactionManager
import tools.jackson.databind.ObjectMapper

@Component
class ProjectMcpTools(
  private val mcpRequestContext: McpRequestContext,
  private val projectsFacade: ProjectsFacade,
  private val projectStatsFacade: ProjectStatsFacade,
  private val objectMapper: ObjectMapper,
  private val transactionManager: PlatformTransactionManager,
) : McpToolsProvider {
  private val listProjectsSpec =
    buildSpec(ProjectsController::getAll, "list_projects").copy(allowsOAuthToken = true)
  private val createProjectSpec = buildSpec(ProjectsController::createProject, "create_project")
  private val getProjectSpec = buildSpec(ProjectsController::get, "get_project")
  private val getLanguageStatsSpec =
    buildSpec(ProjectStatsController::getProjectStats, "get_project_language_statistics")

  override fun register(registrar: McpToolRegistrar) {
    registrar.addTool(
      "list_projects",
      "List projects",
      McpToolEffect.READ_ONLY,
      "List Tolgee projects accessible to the current user. An OAuth token lists only the projects it was " +
        "authorized for. Returns up to 100 results per page.",
      toolSchema {
        string("search", "Optional search query to filter projects by name")
        number("page", "Optional: page number (0-based, default 0)")
      },
      spec = listProjectsSpec,
      output =
        pagedOutputSchema("The projects of this page") {
          projectFields()
          string("organizationOwnerName", "Name of the organization that owns the project")
          string("organizationOwnerSlug", "Slug of the organization that owns the project")
          boolean("useNamespaces", "Whether the project uses namespaces")
          boolean("useBranching", "Whether the project uses branching")
        },
    ) { request ->
      mcpRequestContext.executeAs(listProjectsSpec) {
        val search = request.arguments?.getString("search")
        val pageNum = request.arguments?.getInt("page") ?: 0
        val projects = projectsFacade.findPermitted(PageRequest.of(pageNum, 100), search, literalSearch = true)
        val result =
          pagedResponse(projects) { p ->
            mapOf(
              "id" to p.id,
              "name" to p.name,
              "slug" to p.slug,
              "description" to p.description,
              "organizationOwnerName" to p.organizationOwner.name,
              "organizationOwnerSlug" to p.organizationOwner.slug,
              "useNamespaces" to p.useNamespaces,
              "useBranching" to p.useBranching,
            )
          }
        textResult(objectMapper.writeValueAsString(result))
      }
    }

    registrar.addTool(
      "create_project",
      "Create project",
      McpToolEffect.WRITE,
      "Create a new Tolgee project with its initial languages in an organization the user may create projects in. " +
        "Needs a personal access token: a project API key or an OAuth token for one project cannot create projects.",
      toolSchema {
        string("name", "Project name", required = true)
        number("organizationId", "ID of the organization to create the project in", required = true)
        objectArray("languages", "Initial languages for the project", required = true) {
          string("name", "Language name (e.g. 'English')", required = true)
          string("tag", "Language tag (e.g. 'en')", required = true)
          string("originalName", "Original name of the language. Defaults to the value of 'name'.")
          string("flagEmoji", "Flag emoji for the language")
        }
        string("baseLanguageTag", "Tag of the base language (default: first language)")
      },
      spec = createProjectSpec,
      output = outputSchema { projectFields() },
    ) { request ->
      mcpRequestContext.executeAs(createProjectSpec) {
        val args = request.arguments
        val languages =
          args.requireList("languages").map { lang ->
            LanguageRequest(
              name = lang.requireString("name"),
              tag = lang.requireString("tag"),
              originalName = lang.getString("originalName") ?: lang.requireString("name"),
              flagEmoji = lang.getString("flagEmoji"),
            )
          }

        val dto =
          CreateProjectRequest(
            name = args.requireString("name"),
            organizationId = args.requireLong("organizationId"),
            languages = languages,
            baseLanguageTag = args.getString("baseLanguageTag"),
          )

        executeInNewTransaction(transactionManager) {
          val project = projectsFacade.createProject(dto)
          val result =
            mapOf(
              "id" to project.id,
              "name" to project.name,
              "slug" to project.slug,
              "description" to project.description,
            )
          textResult(objectMapper.writeValueAsString(result))
        }
      }
    }

    registrar.addTool(
      "get_project_language_statistics",
      "Get project language statistics",
      McpToolEffect.READ_ONLY,
      "Get translation progress for each language in a project, counted two ways: in keys " +
        "(translatedKeys, reviewedKeys, untranslatedKeys and the matching ...KeysPercentage) and in words of the " +
        "base language text (...Words and ...WordsPercentage), so a key with a long text weighs more in the " +
        "word numbers. Translated means translated and not yet reviewed; the three states add up to all keys. " +
        "Percentages are rounded to two decimals.",
      toolSchema {
        projectId()
      },
      spec = getLanguageStatsSpec,
      output =
        outputSchema {
          objectArray("items", "One entry per language of the project") {
            string("languageTag", "Tag of the language", nullable = true)
            string("languageName", "Name of the language", nullable = true)
            number("translatedKeys", "Keys translated and not yet reviewed")
            number("reviewedKeys", "Keys with a reviewed translation")
            number("untranslatedKeys", "Keys without a translation")
            number("translatedKeysPercentage", "Share of translatedKeys in all keys, in percent")
            number("reviewedKeysPercentage", "Share of reviewedKeys in all keys, in percent")
            number("untranslatedKeysPercentage", "Share of untranslatedKeys in all keys, in percent")
            number("translatedWords", "Base language words of the translated keys")
            number("reviewedWords", "Base language words of the reviewed keys")
            number("untranslatedWords", "Base language words of the untranslated keys")
            number("translatedWordsPercentage", "Share of translatedWords in all words, in percent")
            number("reviewedWordsPercentage", "Share of reviewedWords in all words, in percent")
            number("untranslatedWordsPercentage", "Share of untranslatedWords in all words, in percent")
          }
        },
    ) { request ->
      mcpRequestContext.executeAs(getLanguageStatsSpec, request.arguments.getProjectId()) {
        val result =
          projectStatsFacade.getLanguageStats().map { (lang, stat) ->
            val keys = stat.translatedKeys + stat.reviewedKeys + stat.untranslatedKeys
            mapOf(
              "languageTag" to lang?.tag,
              "languageName" to lang?.name,
              "translatedKeys" to stat.translatedKeys,
              "reviewedKeys" to stat.reviewedKeys,
              "untranslatedKeys" to stat.untranslatedKeys,
              "translatedKeysPercentage" to percentage(stat.translatedKeys, keys),
              "reviewedKeysPercentage" to percentage(stat.reviewedKeys, keys),
              "untranslatedKeysPercentage" to percentage(stat.untranslatedKeys, keys),
              "translatedWords" to stat.translatedWords,
              "reviewedWords" to stat.reviewedWords,
              "untranslatedWords" to stat.untranslatedWords,
              "translatedWordsPercentage" to roundToTwoDecimals(stat.translatedPercentage),
              "reviewedWordsPercentage" to roundToTwoDecimals(stat.reviewedPercentage),
              "untranslatedWordsPercentage" to roundToTwoDecimals(stat.untranslatedPercentage),
            )
          }
        textResult(objectMapper.writeValueAsString(mapOf("items" to result)))
      }
    }

    registrar.addTool(
      "get_project",
      "Get project",
      McpToolEffect.READ_ONLY,
      "Get what a Tolgee project is set up for, to know in advance which tools will work: its languages and base " +
        "language, whether it uses namespaces and branching, whether suggestions are on (suggestionsMode), " +
        "the optional features the server offers for it (enabledFeatures, e.g. BRANCHING, GLOSSARY) " +
        "and the permission scopes the current credential has in it (scopes, e.g. keys.create).",
      toolSchema {
        projectId()
      },
      spec = getProjectSpec,
      output =
        outputSchema {
          projectFields()
          string("baseLanguageTag", "Tag of the base language", nullable = true)
          objectArray("languages", "The languages of the project") {
            string("tag", "Language tag (e.g. 'de')")
            string("name", "Display name of the language")
            boolean("base", "Whether it is the base language")
          }
          boolean("useNamespaces", "Whether the project uses namespaces")
          boolean("useBranching", "Whether the project uses branching")
          string(
            "suggestionsMode",
            "Whether translation suggestions are on",
            enum = SuggestionsMode.entries.map { it.name },
          )
          string(
            "translationProtection",
            "Which translations are protected from direct changes",
            enum = TranslationProtection.entries.map { it.name },
          )
          stringArray("enabledFeatures", "Optional features the server offers for the project (e.g. BRANCHING)")
          stringArray("scopes", "Permission scopes the current credential has in the project, sorted")
        },
    ) { request ->
      mcpRequestContext.executeAs(getProjectSpec, request.arguments?.getProjectId()) {
        val detail = projectsFacade.getDetail()
        val project = detail.project
        val result =
          mapOf(
            "id" to project.id,
            "name" to project.name,
            "slug" to project.slug,
            "description" to project.description,
            "baseLanguageTag" to detail.languages.find { it.base }?.tag,
            "languages" to detail.languages.map { mapOf("tag" to it.tag, "name" to it.name, "base" to it.base) },
            "useNamespaces" to project.useNamespaces,
            "useBranching" to project.useBranching,
            "suggestionsMode" to project.suggestionsMode.name,
            "translationProtection" to project.translationProtection.name,
            "enabledFeatures" to detail.enabledFeatures.map { it.name },
            "scopes" to detail.scopes.map { it.value }.sorted(),
          )
        textResult(objectMapper.writeValueAsString(result))
      }
    }
  }

  private fun percentage(
    part: Long,
    total: Long,
  ): Double {
    if (total == 0L) return 0.0
    return roundToTwoDecimals(part * 100.0 / total)
  }

  private fun roundToTwoDecimals(value: Double): Double = Math.round(value * 100) / 100.0
}
