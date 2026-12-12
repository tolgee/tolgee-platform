package io.tolgee.mcp.tools

import io.modelcontextprotocol.spec.McpSchema.CallToolRequest
import io.modelcontextprotocol.spec.McpSchema.CallToolResult
import io.tolgee.api.v2.controllers.glossary.GlossaryActivityFacade
import io.tolgee.api.v2.controllers.glossary.GlossaryFacade
import io.tolgee.constants.Message
import io.tolgee.exceptions.BadRequestException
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
import tools.jackson.databind.ObjectMapper

@Component
@ConditionalOnClass(name = ["io.tolgee.ee.api.v2.controllers.glossary.GlossaryController"])
class GlossaryMcpTools(
  private val mcpRequestContext: McpRequestContext,
  private val glossaryFacade: GlossaryFacade,
  private val glossaryActivityFacade: GlossaryActivityFacade,
  private val objectMapper: ObjectMapper,
  private val transactionManager: PlatformTransactionManager,
) : McpToolsProvider {
  companion object {
    private const val CONTROLLERS = "io.tolgee.ee.api.v2.controllers.glossary"
    private const val DTOS = "io.tolgee.ee.data.glossary"
    private const val MAX_DELETED_TERMS = 100
    private val long = Long::class.javaPrimitiveType!!
    private val glossaryController = Class.forName("$CONTROLLERS.GlossaryController")
    private val termController = Class.forName("$CONTROLLERS.GlossaryTermController")
    private val translationController = Class.forName("$CONTROLLERS.GlossaryTermTranslationController")
    private val activityController = Class.forName("$CONTROLLERS.GlossaryActivityController")

    private fun spec(
      controller: Class<*>,
      method: String,
      tool: String,
      vararg paramTypes: Class<*>,
    ) = buildSpec(controller, method, tool, *paramTypes).copy(allowsOAuthToken = true)

    private fun readSpec(
      controller: Class<*>,
      method: String,
      tool: String,
      vararg paramTypes: Class<*>,
    ) = spec(controller, method, tool, *paramTypes).copy(
      oauthAnyOfOrgScopes = setOf(Scope.ORGANIZATION_GLOSSARIES_MANAGE, Scope.ORGANIZATION_GLOSSARY_TERMS_MANAGE),
    )
  }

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

  override fun register(registrar: McpToolRegistrar) {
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
          pagedResponse(page) { it.toMap() }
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
          glossaryFacade.get(glossaryId).toMap() +
            mapOf(
              "assignedProjects" to
                glossaryFacade.getAssignedProjects(glossaryId).map { mapOf("id" to it.id, "name" to it.name) },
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
            ).toMap()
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
            ).toMap()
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
          mapOf("deleted" to true)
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
            term.toMap() +
              mapOf(
                "translations" to term.translations.map { mapOf("languageTag" to it.languageTag, "text" to it.text) },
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
          term.toMap() + mapOf("text" to translation?.text)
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
          term.toMap() + mapOf("text" to translation?.text)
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
            throw BadRequestException(Message.REQUEST_VALIDATION_ERROR, listOf("termIds"))
          }
          glossaryFacade.deleteTerms(args.requireLong("glossaryId"), termIds)
          mapOf("deleted" to true)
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
          mapOf("languageTag" to languageTag, "text" to translation?.text)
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
                ?: throw BadRequestException(Message.REQUEST_VALIDATION_ERROR, listOf("type"))
            }
          val page =
            glossaryActivityFacade.getActivity(
              pageOf(args),
              type?.let { listOf(it) },
              args.getLong("glossaryId"),
            )
          pagedResponse(page) {
            mapOf(
              "revisionId" to it.revisionId,
              "timestamp" to it.timestamp,
              "type" to it.type,
              "authorId" to it.authorId,
              "authorUsername" to it.authorUsername,
              "counts" to it.counts,
            )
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
            mapOf(
              "entityClass" to it.entityClass,
              "entityId" to it.entityId,
              "exists" to it.exists,
              "modifications" to it.modifications,
              "description" to it.description,
              "relations" to it.describingRelations,
            )
          }
        },
    )
  }

  private fun inOrganization(
    spec: ToolEndpointSpec,
    block: (Map<String, Any?>) -> Any?,
  ): (CallToolRequest) -> CallToolResult =
    { request ->
      val args = request.arguments
      mcpRequestContext.executeInOrganization(spec, args.requireLong("organizationId")) {
        executeInNewTransaction(transactionManager) {
          textResult(objectMapper.writeValueAsString(block(args)))
        }
      }
    }

  private fun pageOf(args: Map<String, Any?>) = PageRequest.of(args.getInt("page") ?: 0, 100, Sort.by("id"))

  private fun Glossary.toMap() = mapOf("id" to id, "name" to name, "baseLanguageTag" to baseLanguageTag)

  private fun GlossaryTerm.toMap() =
    mapOf(
      "id" to id,
      "description" to description,
      "flagNonTranslatable" to flagNonTranslatable,
      "flagCaseSensitive" to flagCaseSensitive,
      "flagAbbreviation" to flagAbbreviation,
      "flagForbiddenTerm" to flagForbiddenTerm,
    )

  private fun SchemaBuilder.glossaryId() = number("glossaryId", "ID of the glossary", required = true)

  private fun SchemaBuilder.termFlags() {
    boolean("flagNonTranslatable", "The term stays the same in every language")
    boolean("flagCaseSensitive", "Matching the term distinguishes uppercase and lowercase")
    boolean("flagAbbreviation", "The term is a shortened form of a word or phrase")
    boolean("flagForbiddenTerm", "The term must not be used in translations")
  }
}
