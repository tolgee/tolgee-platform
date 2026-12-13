package io.tolgee.mcp.tools

import io.tolgee.api.v2.controllers.ProjectStatsController
import io.tolgee.api.v2.controllers.ProjectStatsFacade
import io.tolgee.api.v2.controllers.project.ProjectsController
import io.tolgee.api.v2.controllers.project.ProjectsFacade
import io.tolgee.dtos.request.LanguageRequest
import io.tolgee.dtos.request.project.CreateProjectRequest
import io.tolgee.mcp.McpRequestContext
import io.tolgee.mcp.McpToolsProvider
import io.tolgee.mcp.RateLimitSpec
import io.tolgee.mcp.buildSpec
import io.tolgee.util.executeInNewTransaction
import org.springframework.data.domain.PageRequest
import org.springframework.stereotype.Component
import org.springframework.transaction.PlatformTransactionManager

@Component
class ProjectMcpTools(
  private val mcpRequestContext: McpRequestContext,
  private val projectsFacade: ProjectsFacade,
  private val projectStatsFacade: ProjectStatsFacade,
  private val transactionManager: PlatformTransactionManager,
) : McpToolsProvider {
  private val listProjectsSpec =
    buildSpec(ProjectsController::getAll, "list_projects").copy(allowsOAuthToken = true)
  private val createProjectSpec =
    buildSpec(ProjectsController::createProject, "create_project").copy(
      allowsOAuthToken = true,
      rateLimitPolicy = RateLimitSpec(limit = 10, refillDurationInMs = 60_000),
    )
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
    ) { request ->
      mcpRequestContext.executeAs(listProjectsSpec) {
        val search = request.arguments?.getString("search")
        val pageNum = request.arguments?.getInt("page") ?: 0
        val projects = projectsFacade.findPermitted(PageRequest.of(pageNum, 100), search, literalSearch = true)
        pagedResponse(projects) { p ->
          ListedProject(
            ProjectResult(p.id, p.name, p.slug, p.description),
            organizationOwnerId = p.organizationOwner.id,
            organizationOwnerName = p.organizationOwner.name,
            organizationOwnerSlug = p.organizationOwner.slug,
            useNamespaces = p.useNamespaces,
            useBranching = p.useBranching,
          )
        }
      }
    }

    registrar.addTool(
      "create_project",
      "Create project",
      McpToolEffect.WRITE,
      "Create a new Tolgee project with its initial languages in an organization the user may create projects in. " +
        "A project API key or an OAuth token for one project cannot create projects. An OAuth token can do this " +
        "only when it was authorized for all projects and holds the organization-projects.create scope.",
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
          ProjectResult(project.id, project.name, project.slug, project.description)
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
        "Percentages are rounded to two decimals. Returns them in items, one entry per language.",
      toolSchema {
        projectId()
      },
      spec = getLanguageStatsSpec,
    ) { request ->
      mcpRequestContext.executeAs(getLanguageStatsSpec, request.arguments.getProjectId()) {
        ProjectLanguageStatistics(
          projectStatsFacade.getLanguageStats().map { (lang, stat) ->
            val keys = stat.translatedKeys + stat.reviewedKeys + stat.untranslatedKeys
            LanguageStatistics(
              languageTag = lang?.tag,
              languageName = lang?.name,
              translatedKeys = stat.translatedKeys,
              reviewedKeys = stat.reviewedKeys,
              untranslatedKeys = stat.untranslatedKeys,
              translatedKeysPercentage = percentage(stat.translatedKeys, keys),
              reviewedKeysPercentage = percentage(stat.reviewedKeys, keys),
              untranslatedKeysPercentage = percentage(stat.untranslatedKeys, keys),
              translatedWords = stat.translatedWords,
              reviewedWords = stat.reviewedWords,
              untranslatedWords = stat.untranslatedWords,
              translatedWordsPercentage = roundToTwoDecimals(stat.translatedPercentage),
              reviewedWordsPercentage = roundToTwoDecimals(stat.reviewedPercentage),
              untranslatedWordsPercentage = roundToTwoDecimals(stat.untranslatedPercentage),
            )
          },
        )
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
    ) { request ->
      mcpRequestContext.executeAs(getProjectSpec, request.arguments?.getProjectId()) {
        val detail = projectsFacade.getDetail()
        val project = detail.project
        ProjectSetup(
          ProjectResult(project.id, project.name, project.slug, project.description),
          baseLanguageTag = detail.languages.find { it.base }?.tag,
          languages = detail.languages.map { ProjectLanguage(it.tag, it.name, it.base) },
          useNamespaces = project.useNamespaces,
          useBranching = project.useBranching,
          suggestionsMode = project.suggestionsMode,
          translationProtection = project.translationProtection,
          enabledFeatures = detail.enabledFeatures.map { it.name },
          scopes = detail.scopes.map { it.value }.sorted(),
        )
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
