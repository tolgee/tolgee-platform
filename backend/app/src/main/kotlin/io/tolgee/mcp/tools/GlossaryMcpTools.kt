package io.tolgee.mcp.tools

import io.modelcontextprotocol.spec.McpSchema.CallToolRequest
import io.tolgee.api.v2.controllers.glossary.GlossaryActivityFacade
import io.tolgee.api.v2.controllers.glossary.GlossaryFacade
import io.tolgee.mcp.McpRequestContext
import io.tolgee.mcp.McpToolsProvider
import io.tolgee.mcp.ToolEndpointSpec
import io.tolgee.mcp.buildSpec
import io.tolgee.model.enums.Scope
import io.tolgee.model.glossary.Glossary
import io.tolgee.model.glossary.GlossaryTerm
import io.tolgee.util.executeInNewTransaction
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass
import org.springframework.data.domain.PageRequest
import org.springframework.data.domain.Pageable
import org.springframework.data.domain.Sort
import org.springframework.stereotype.Component
import org.springframework.transaction.PlatformTransactionManager

@Component
@ConditionalOnClass(name = ["io.tolgee.ee.api.v2.controllers.glossary.GlossaryController"])
class GlossaryMcpTools(
  private val mcpRequestContext: McpRequestContext,
  private val glossaryFacade: GlossaryFacade,
  private val glossaryActivityFacade: GlossaryActivityFacade,
  private val transactionManager: PlatformTransactionManager,
) : McpToolsProvider {
  private val listGlossariesSpec =
    readSpec(glossaryController, "getAll", "list_glossaries", long, Pageable::class.java, String::class.java)
  private val getGlossarySpec = readSpec(glossaryController, "get", "get_glossary", long, long)
  private val createGlossarySpec =
    spec(glossaryController, "create", "create_glossary", long, Class.forName("$DTOS.CreateGlossaryRequest"))
  private val updateGlossarySpec =
    spec(glossaryController, "update", "update_glossary", long, long, Class.forName("$DTOS.UpdateGlossaryRequest"))
  private val deleteGlossarySpec = spec(glossaryController, "delete", "delete_glossary", long, long)
  private val listTermsSpec =
    readSpec(
      termController,
      "getAllWithTranslations",
      "list_glossary_terms",
      long,
      long,
      Pageable::class.java,
      String::class.java,
      List::class.java,
    )
  private val createTermSpec =
    spec(
      termController,
      "create",
      "create_glossary_term",
      long,
      long,
      Class.forName("$DTOS.CreateGlossaryTermWithTranslationRequest"),
    )
  private val updateTermSpec =
    spec(
      termController,
      "update",
      "update_glossary_term",
      long,
      long,
      long,
      Class.forName("$DTOS.UpdateGlossaryTermWithTranslationRequest"),
    )
  private val deleteTermsSpec =
    spec(
      termController,
      "deleteMultiple",
      "delete_glossary_terms",
      long,
      long,
      Class.forName("$DTOS.DeleteMultipleGlossaryTermsRequest"),
    )
  private val setTranslationSpec =
    spec(
      translationController,
      "update",
      "set_glossary_term_translation",
      long,
      long,
      long,
      Class.forName("$DTOS.UpdateGlossaryTermTranslationRequest"),
    )

  private val listActivitySpec =
    spec(
      activityController,
      "getGlossaryActivity",
      "list_glossary_activity",
      long,
      Pageable::class.java,
      List::class.java,
      Long::class.javaObjectType,
    )
  private val listModifiedEntitiesSpec =
    spec(
      activityController,
      "getGlossaryActivityModifiedEntities",
      "list_glossary_activity_modified_entities",
      long,
      long,
      Pageable::class.java,
      List::class.java,
    )

  private val listProjectGlossariesSpec =
    buildSpec(projectController, "getAssignedGlossaries", "list_project_glossaries")
  private val getHighlightsSpec =
    buildSpec(
      highlightsController,
      "getHighlights",
      "get_glossary_highlights",
      Class.forName("$DTOS.GlossaryHighlightsRequest"),
    )

  override fun register(registrar: McpToolRegistrar) {
    registrar.addTool(
      "list_project_glossaries",
      "List project glossaries",
      McpToolEffect.READ_ONLY,
      "List the glossaries assigned to a Tolgee project.",
      toolSchema {
        projectId()
      },
      spec = listProjectGlossariesSpec,
    ) { request ->
      mcpRequestContext.executeAs(listProjectGlossariesSpec, request.arguments.getProjectId()) {
        executeInNewTransaction(transactionManager) {
          ProjectGlossaries(glossaryFacade.getAssignedToProject().map { it.toResult() })
        }
      }
    }

    registrar.addTool(
      "get_glossary_highlights",
      "Get glossary highlights",
      McpToolEffect.READ_ONLY,
      "Find the terms of the project's glossaries that occur in a text. Returns each occurrence with its " +
        "position in the text and the term with its translations.",
      toolSchema {
        projectId()
        string("text", "The text to search for glossary terms", required = true)
        string("languageTag", "Tag of the language the text is written in (e.g. 'en')", required = true)
      },
      spec = getHighlightsSpec,
    ) { request ->
      mcpRequestContext.executeAs(getHighlightsSpec, request.arguments.getProjectId()) {
        executeInNewTransaction(transactionManager) {
          val highlights =
            glossaryFacade.getHighlights(
              request.arguments.requireString("text"),
              request.arguments.requireString("languageTag"),
            )
          GlossaryHighlights(
            highlights.map { highlight ->
              val term = highlight.value.term
              GlossaryHighlight(
                highlight.position.start,
                highlight.position.end,
                term.glossary.id,
                ListedGlossaryTerm(
                  term.toResult(),
                  term.translations.map { GlossaryTermTranslationResult(it.languageTag, it.text) },
                ),
              )
            },
          )
        }
      }
    }

    registrar.addTool(
      "list_glossaries",
      "List glossaries",
      McpToolEffect.READ_ONLY,
      "List the glossaries of a Tolgee organization. Returns up to 100 results per page.",
      toolSchema {
        organizationId()
        string("search", "Optional: search filter for glossary names")
        number("page", "Optional: page number (0-based, default 0)")
      },
      spec = listGlossariesSpec,
      handler =
        inOrganization(listGlossariesSpec) { args ->
          val page = glossaryFacade.getPaged(pageOf(args), args.getString("search"))
          pagedResponse(page) { it.toResult() }
        },
    )

    registrar.addTool(
      "get_glossary",
      "Get glossary",
      McpToolEffect.READ_ONLY,
      "Get one glossary of a Tolgee organization, including the projects it is assigned to.",
      toolSchema {
        organizationId()
        glossaryId()
      },
      spec = getGlossarySpec,
      handler =
        inOrganization(getGlossarySpec) { args ->
          val glossaryId = args.requireLong("glossaryId")
          GlossaryDetail(
            glossaryFacade.get(glossaryId).toResult(),
            glossaryFacade.getAssignedProjects(glossaryId).map { GlossaryProject(it.id, it.name) },
          )
        },
    )

    registrar.addTool(
      "create_glossary",
      "Create glossary",
      McpToolEffect.WRITE,
      "Create a glossary in a Tolgee organization.",
      toolSchema {
        organizationId()
        string("name", "Glossary name, at most 50 characters", required = true)
        string("baseLanguageTag", "Tag of the language the terms are written in (e.g. 'en')", required = true)
        numberArray("assignedProjectIds", "IDs of the organization's projects that use the glossary (default: none)")
      },
      spec = createGlossarySpec,
      handler =
        inOrganization(createGlossarySpec) { args ->
          glossaryFacade
            .create(
              args.requireString("name"),
              args.requireString("baseLanguageTag"),
              args.getLongList("assignedProjectIds").orEmpty().toSet(),
            ).toResult()
        },
    )

    registrar.addTool(
      "update_glossary",
      "Update glossary",
      McpToolEffect.IDEMPOTENT_WRITE,
      "Update a glossary of a Tolgee organization. Arguments left out keep their current value. " +
        "Changing the base language moves the terms' base translations to the new language.",
      toolSchema {
        organizationId()
        glossaryId()
        string("name", "New glossary name, at most 50 characters")
        string("baseLanguageTag", "New tag of the language the terms are written in")
        numberArray("assignedProjectIds", "IDs of the projects that use the glossary; replaces the current list")
      },
      spec = updateGlossarySpec,
      handler =
        inOrganization(updateGlossarySpec) { args ->
          val glossaryId = args.requireLong("glossaryId")
          val current = glossaryFacade.get(glossaryId)
          glossaryFacade
            .update(
              glossaryId,
              args.getString("name") ?: current.name,
              args.getString("baseLanguageTag") ?: current.baseLanguageTag,
              args.getLongList("assignedProjectIds")?.toSet(),
            ).toResult()
        },
    )

    registrar.addTool(
      "delete_glossary",
      "Delete glossary",
      McpToolEffect.DESTRUCTIVE,
      "Delete a glossary of a Tolgee organization. Only a glossary without terms can be deleted: " +
        "delete its terms first with delete_glossary_terms.",
      toolSchema {
        organizationId()
        glossaryId()
      },
      spec = deleteGlossarySpec,
      handler =
        inOrganization(deleteGlossarySpec) { args ->
          glossaryFacade.deleteEmpty(args.requireLong("glossaryId"))
          DeletedGlossary(deleted = true)
        },
    )

    registrar.addTool(
      "list_glossary_terms",
      "List glossary terms",
      McpToolEffect.READ_ONLY,
      "List the terms of a glossary with their translations. Returns up to 100 results per page.",
      toolSchema {
        organizationId()
        glossaryId()
        string("search", "Optional: search in term descriptions and base language texts")
        number("page", "Optional: page number (0-based, default 0)")
      },
      spec = listTermsSpec,
      handler =
        inOrganization(listTermsSpec) { args ->
          val page =
            glossaryFacade.getTermsWithTranslationsPaged(
              args.requireLong("glossaryId"),
              pageOf(args),
              args.getString("search"),
              null,
            )
          pagedResponse(page) { term ->
            ListedGlossaryTerm(
              term.toResult(),
              term.translations.map { GlossaryTermTranslationResult(it.languageTag, it.text) },
            )
          }
        },
    )

    registrar.addTool(
      "create_glossary_term",
      "Create glossary term",
      McpToolEffect.WRITE,
      "Create a term in a glossary. The text is the term in the glossary's base language.",
      toolSchema {
        organizationId()
        glossaryId()
        string("text", "The term in the glossary's base language, at most 50 characters", required = true)
        string("description", "Explanation or definition of the term, at most 500 characters")
        termFlags()
      },
      spec = createTermSpec,
      handler =
        inOrganization(createTermSpec) { args ->
          val (term, translation) =
            glossaryFacade.createTerm(
              args.requireLong("glossaryId"),
              args.requireString("text"),
              args.getString("description") ?: "",
              args.getBoolean("flagNonTranslatable") ?: false,
              args.getBoolean("flagCaseSensitive") ?: false,
              args.getBoolean("flagAbbreviation") ?: false,
              args.getBoolean("flagForbiddenTerm") ?: false,
            )
          GlossaryTermWithText(term.toResult(), translation?.text)
        },
    )

    registrar.addTool(
      "update_glossary_term",
      "Update glossary term",
      McpToolEffect.IDEMPOTENT_WRITE,
      "Update a term of a glossary. Arguments left out keep their current value. " +
        "Marking a term as non-translatable deletes its translations in all languages except the base language.",
      toolSchema {
        organizationId()
        glossaryId()
        number("termId", "ID of the term", required = true)
        string("text", "The term in the glossary's base language, at most 50 characters")
        string("description", "Explanation or definition of the term, at most 500 characters")
        termFlags()
      },
      spec = updateTermSpec,
      handler =
        inOrganization(updateTermSpec) { args ->
          val (term, translation) =
            glossaryFacade.updateTerm(
              args.requireLong("glossaryId"),
              args.requireLong("termId"),
              args.getString("text"),
              args.getString("description"),
              args.getBoolean("flagNonTranslatable"),
              args.getBoolean("flagCaseSensitive"),
              args.getBoolean("flagAbbreviation"),
              args.getBoolean("flagForbiddenTerm"),
            )
          GlossaryTermWithText(term.toResult(), translation?.text)
        },
    )

    registrar.addTool(
      "delete_glossary_terms",
      "Delete glossary terms",
      McpToolEffect.DESTRUCTIVE,
      "Delete terms of a glossary together with their translations. At most $MAX_DELETED_TERMS terms per call.",
      toolSchema {
        organizationId()
        glossaryId()
        numberArray("termIds", "IDs of the terms to delete, at most $MAX_DELETED_TERMS", required = true)
      },
      spec = deleteTermsSpec,
      handler =
        inOrganization(deleteTermsSpec) { args ->
          val termIds = args.getLongList("termIds")?.toSet().orEmpty()
          if (termIds.isEmpty() || termIds.size > MAX_DELETED_TERMS) {
            invalidArgument("termIds", "between 1 and $MAX_DELETED_TERMS IDs")
          }
          glossaryFacade.deleteTerms(args.requireLong("glossaryId"), termIds)
          DeletedGlossaryTerms(deleted = true)
        },
    )

    registrar.addTool(
      "set_glossary_term_translation",
      "Set glossary term translation",
      McpToolEffect.IDEMPOTENT_WRITE,
      "Set the translation of a glossary term in one language. An empty text deletes the translation.",
      toolSchema {
        organizationId()
        glossaryId()
        number("termId", "ID of the term", required = true)
        string("languageTag", "Tag of the language of the translation (e.g. 'de')", required = true)
        string("text", "The translation, at most 50 characters. An empty string deletes it.", required = true)
      },
      spec = setTranslationSpec,
      handler =
        inOrganization(setTranslationSpec) { args ->
          val languageTag = args.requireString("languageTag")
          val translation =
            glossaryFacade.setTermTranslation(
              args.requireLong("glossaryId"),
              args.requireLong("termId"),
              languageTag,
              args.requireString("text"),
            )
          GlossaryTermTranslationResult(languageTag, translation?.text)
        },
    )

    registrar.addTool(
      "list_glossary_activity",
      "List glossary activity",
      McpToolEffect.READ_ONLY,
      "List the changes made to the glossaries of a Tolgee organization, newest first. " +
        "Deleted glossaries, terms and translations can be recovered from it: " +
        "list_glossary_activity_modified_entities returns the deleted data of one revision. " +
        "Returns up to 100 results per page.",
      toolSchema {
        organizationId()
        string("type", "Optional: only this type of change", enum = GlossaryActivityFacade.TYPES.map { it.name })
        number("glossaryId", "Optional: only changes of this glossary, its terms and their translations")
        number("page", "Optional: page number (0-based, default 0)")
      },
      spec = listActivitySpec,
      handler =
        inOrganization(listActivitySpec) { args ->
          val type =
            args.getString("type")?.let { name ->
              GlossaryActivityFacade.TYPES.find { it.name == name }
                ?: invalidArgument("type", "unknown type")
            }
          val page =
            glossaryActivityFacade.getActivity(
              pageOf(args),
              type?.let { listOf(it) },
              args.getLong("glossaryId"),
            )
          pagedResponse(page) {
            GlossaryActivity(it.revisionId, it.timestamp, it.type.name, it.authorId, it.authorUsername, it.counts)
          }
        },
    )

    registrar.addTool(
      "list_glossary_activity_modified_entities",
      "List entities modified by a glossary activity",
      McpToolEffect.READ_ONLY,
      "List the glossaries, terms and term translations changed in one revision from list_glossary_activity, " +
        "each with the old and new value of every changed property. A deleted entity has only old values. " +
        "The relations tie a GlossaryTermTranslation to its term and a GlossaryTerm to its glossary. " +
        "Returns up to 100 results per page.",
      toolSchema {
        organizationId()
        number("revisionId", "ID of the revision, as list_glossary_activity returns it", required = true)
        stringArray(
          "entityClasses",
          "Optional: only entities of these classes",
          enum = listOf("Glossary", "GlossaryTerm", "GlossaryTermTranslation"),
        )
        number("page", "Optional: page number (0-based, default 0)")
      },
      spec = listModifiedEntitiesSpec,
      handler =
        inOrganization(listModifiedEntitiesSpec) { args ->
          val page =
            glossaryActivityFacade.getModifiedEntities(
              args.requireLong("revisionId"),
              pageOf(args),
              args.getStringList("entityClasses"),
            )
          pagedResponse(page) {
            GlossaryModifiedEntity(
              it.entityClass,
              it.entityId,
              it.exists,
              it.modifications,
              it.description,
              it.describingRelations,
            )
          }
        },
    )
  }

  private fun <T> inOrganization(
    spec: ToolEndpointSpec,
    block: (Map<String, Any?>) -> T,
  ): (CallToolRequest) -> T =
    { request ->
      val args = request.arguments
      mcpRequestContext.executeInOrganization(spec, args.requireLong("organizationId")) {
        executeInNewTransaction(transactionManager) { block(args) }
      }
    }

  private fun pageOf(args: Map<String, Any?>) = PageRequest.of(args.getInt("page") ?: 0, 100, Sort.by("id"))

  private fun Glossary.toResult() = GlossaryResult(id, name, baseLanguageTag)

  private fun GlossaryTerm.toResult() =
    GlossaryTermResult(id, description, flagNonTranslatable, flagCaseSensitive, flagAbbreviation, flagForbiddenTerm)

  private fun SchemaBuilder.glossaryId() = number("glossaryId", "ID of the glossary", required = true)

  private fun SchemaBuilder.termFlags() {
    boolean("flagNonTranslatable", "The term stays the same in every language")
    boolean("flagCaseSensitive", "Matching the term distinguishes uppercase and lowercase")
    boolean("flagAbbreviation", "The term is a shortened form of a word or phrase")
    boolean("flagForbiddenTerm", "The term must not be used in translations")
  }

  companion object {
    private const val CONTROLLERS = "io.tolgee.ee.api.v2.controllers.glossary"
    private const val DTOS = "io.tolgee.ee.data.glossary"
    private const val MAX_DELETED_TERMS = 100
    private val long = Long::class.javaPrimitiveType!!
    private val glossaryController = Class.forName("$CONTROLLERS.GlossaryController")
    private val termController = Class.forName("$CONTROLLERS.GlossaryTermController")
    private val translationController = Class.forName("$CONTROLLERS.GlossaryTermTranslationController")
    private val activityController = Class.forName("$CONTROLLERS.GlossaryActivityController")
    private val projectController = Class.forName("$CONTROLLERS.GlossaryProjectController")
    private val highlightsController = Class.forName("$CONTROLLERS.GlossaryTermHighlightsController")

    private fun readSpec(
      controller: Class<*>,
      method: String,
      tool: String,
      vararg paramTypes: Class<*>,
    ) = spec(controller, method, tool, *paramTypes).copy(
      oauthAnyOfOrgScopes = setOf(Scope.ORGANIZATION_GLOSSARIES_MANAGE, Scope.ORGANIZATION_GLOSSARY_TERMS_MANAGE),
    )

    private fun spec(
      controller: Class<*>,
      method: String,
      tool: String,
      vararg paramTypes: Class<*>,
    ) = buildSpec(controller, method, tool, *paramTypes).copy(allowsOAuthToken = true)
  }
}
