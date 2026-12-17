package io.tolgee.ee.service.assistant

import io.tolgee.activity.ActivityHolder
import io.tolgee.activity.data.ActivityType
import io.tolgee.api.mcp.checkValid
import io.tolgee.component.agentTools.AgentTool
import io.tolgee.component.agentTools.AgentToolResult
import io.tolgee.constants.Feature
import io.tolgee.constants.Message
import io.tolgee.dtos.cacheable.ProjectDto
import io.tolgee.dtos.cacheable.isAdmin
import io.tolgee.ee.data.SetLanguagePromptCustomizationRequest
import io.tolgee.ee.data.SetProjectPromptCustomizationRequest
import io.tolgee.ee.data.glossary.CreateGlossaryTermWithTranslationRequest
import io.tolgee.ee.data.glossary.UpdateGlossaryTermTranslationRequest
import io.tolgee.ee.repository.glossary.GlossaryRepository
import io.tolgee.ee.service.AiPromptCustomizationService
import io.tolgee.ee.service.glossary.GlossaryService
import io.tolgee.ee.service.glossary.GlossaryTermService
import io.tolgee.ee.service.glossary.GlossaryTermTranslationService
import io.tolgee.exceptions.BadRequestException
import io.tolgee.exceptions.NotFoundException
import io.tolgee.exceptions.PermissionException
import io.tolgee.model.enums.Scope
import io.tolgee.model.glossary.GlossaryTerm
import io.tolgee.security.OrganizationHolder
import io.tolgee.security.ProjectContextService
import io.tolgee.security.ProjectHolder
import io.tolgee.security.authentication.AuthenticationFacade
import io.tolgee.security.authorization.OrganizationFeatureGuard
import io.tolgee.service.language.LanguageService
import io.tolgee.service.organization.OrganizationRoleService
import io.tolgee.service.organization.OrganizationService
import io.tolgee.util.executeInNewTransaction
import jakarta.validation.Validator
import org.springframework.data.repository.findByIdOrNull
import org.springframework.stereotype.Component
import org.springframework.transaction.PlatformTransactionManager
import tools.jackson.databind.ObjectMapper

/**
 * EE tools only the in-app assistant offers. Each runs the checks its REST twin gets from the interceptors:
 * [io.tolgee.ee.api.v2.controllers.AiPromptCustomizationController] and the glossary controllers.
 */
@Component
class AssistantEeTools(
  private val projectContextService: ProjectContextService,
  private val projectHolder: ProjectHolder,
  private val organizationHolder: OrganizationHolder,
  private val organizationService: OrganizationService,
  private val organizationRoleService: OrganizationRoleService,
  private val organizationFeatureGuard: OrganizationFeatureGuard,
  private val authenticationFacade: AuthenticationFacade,
  private val activityHolder: ActivityHolder,
  private val aiPromptCustomizationService: AiPromptCustomizationService,
  private val languageService: LanguageService,
  private val glossaryRepository: GlossaryRepository,
  private val glossaryService: GlossaryService,
  private val glossaryTermService: GlossaryTermService,
  private val glossaryTermTranslationService: GlossaryTermTranslationService,
  private val validator: Validator,
  private val objectMapper: ObjectMapper,
  private val transactionManager: PlatformTransactionManager,
) {
  val tools: List<AgentTool> =
    listOf(
      AgentTool(
        name = "get_ai_context",
        title = "Get AI context",
        description =
          "Get the project's AI description and the AI note of every non-base language. The AI translator reads them " +
            "with every translation.",
        inputSchema = schema(mapOf("projectId" to number("ID of the project")), listOf("projectId")),
        destructive = false,
        call = ::getAiContext,
      ),
      AgentTool(
        name = "set_ai_context",
        title = "Set AI context",
        description =
          "Set the project's AI description and AI notes of languages, which the AI translator reads with every " +
            "translation. Writes only what is given and overwrites it.",
        inputSchema =
          schema(
            mapOf(
              "projectId" to number("ID of the project"),
              "description" to string("Optional: what the product is, who it is for, the tone of voice"),
              "languageNotes" to
                objectArray(
                  "Optional: notes for languages, e.g. formality or terms to keep",
                  mapOf("language" to string("Language tag, e.g. 'de'"), "note" to string("The note")),
                  listOf("language", "note"),
                ),
            ),
            listOf("projectId"),
          ),
        destructive = true,
        call = ::setAiContext,
      ),
      AgentTool(
        name = "list_glossary_terms",
        title = "List glossary terms",
        description =
          "List the glossaries assigned to the project (id, name, base language), also empty ones, and their " +
            "terms with translations and flags. Returns at most $MAX_TERMS terms.",
        inputSchema =
          schema(
            mapOf(
              "projectId" to number("ID of the project"),
              "search" to string("Optional: text to search for in the terms"),
            ),
            listOf("projectId"),
          ),
        destructive = false,
        call = ::listGlossaryTerms,
      ),
      AgentTool(
        name = "create_glossary_terms",
        title = "Create glossary terms",
        description =
          "Create terms in a glossary, at most $MAX_TERMS per call. Get glossary ids from list_glossary_terms.",
        inputSchema =
          schema(
            mapOf(
              "glossaryId" to number("ID of the glossary"),
              "terms" to
                objectArray(
                  "Terms to create",
                  mapOf(
                    "text" to string("The term in the glossary's base language"),
                    "description" to string("Optional: what the term means"),
                    "translatable" to
                      boolean("Optional: false keeps the term as it is in every language (default true)"),
                    "caseSensitive" to boolean("Optional: match the case exactly (default false)"),
                    "translations" to
                      mapOf(
                        "type" to "object",
                        "description" to "Optional: translations as {languageTag: text}",
                        "additionalProperties" to mapOf("type" to "string"),
                      ),
                  ),
                  listOf("text"),
                ),
            ),
            listOf("glossaryId", "terms"),
          ),
        destructive = false,
        call = ::createGlossaryTerms,
      ),
    )

  private fun getAiContext(arguments: Map<String, Any?>): AgentToolResult {
    val project = enterProject(arguments, arrayOf(Scope.PROJECT_EDIT, Scope.LANGUAGES_EDIT), isWrite = false)
    checkOrganizationOwner()
    val languageNotes =
      languageService
        .getProjectLanguages(project.id)
        .filter { !it.base }
        .sortedBy { it.tag }
        .map { mapOf("language" to it.tag, "note" to it.aiTranslatorPromptDescription) }
    return result(mapOf("description" to project.aiTranslatorPromptDescription, "languageNotes" to languageNotes))
  }

  @Suppress("UNCHECKED_CAST")
  private fun setAiContext(arguments: Map<String, Any?>): AgentToolResult {
    val languageNotes = arguments["languageNotes"] as? List<Map<String, Any?>>
    val scopes =
      when (languageNotes) {
        null -> arrayOf(Scope.PROJECT_EDIT)
        else -> arrayOf(Scope.PROJECT_EDIT, Scope.LANGUAGES_EDIT)
      }
    val projectId = enterProject(arguments, scopes, isWrite = true).id
    checkOrganizationOwner()
    val projectRequest =
      (arguments["description"] as? String)?.let { SetProjectPromptCustomizationRequest(it) }
    val languageRequests =
      languageNotes.orEmpty().map { note ->
        val tag = note["language"] as? String ?: throw invalid("languageNotes.language")
        val language = languageService.findByTag(tag, projectId) ?: throw NotFoundException(Message.LANGUAGE_NOT_FOUND)
        language.id to SetLanguagePromptCustomizationRequest(note["note"] as? String)
      }
    projectRequest?.let { validator.checkValid(it) }
    languageRequests.forEach { validator.checkValid(it.second) }
    executeInNewTransaction(transactionManager) {
      projectRequest?.let { aiPromptCustomizationService.setProjectPromptCustomization(projectId, it) }
      languageRequests.forEach { (languageId, request) ->
        aiPromptCustomizationService.setLanguagePromptCustomization(projectId, languageId, request)
      }
    }
    return result(mapOf("descriptionSet" to (projectRequest != null), "languageNotesSet" to languageRequests.size))
  }

  private fun listGlossaryTerms(arguments: Map<String, Any?>): AgentToolResult {
    val project = enterProject(arguments, arrayOf(Scope.TRANSLATIONS_VIEW), isWrite = false)
    organizationFeatureGuard.checkFeaturesEnabled(project.organizationOwnerId, arrayOf(Feature.GLOSSARY))
    val search = (arguments["search"] as? String)?.lowercase()
    val glossaries = glossaryService.findAssignedToProject(project.organizationOwnerId, project.id)
    // shortcut: loads every term of the assigned glossaries, page in the database if glossaries get big
    val terms =
      glossaries.asSequence().flatMap { glossary ->
        glossaryTermService.findAllWithTranslations(glossary).asSequence().filter { term ->
          search == null || term.baseText().lowercase().contains(search)
        }
      }
    return result(
      mapOf(
        "glossaries" to
          glossaries.map {
            mapOf(
              "id" to it.id,
              "name" to it.name,
              "baseLanguage" to it.baseLanguageTag,
            )
          },
        "terms" to terms.take(MAX_TERMS).map { it.toResultItem() }.toList(),
      ),
    )
  }

  @Suppress("UNCHECKED_CAST")
  private fun createGlossaryTerms(arguments: Map<String, Any?>): AgentToolResult {
    val glossaryId = (arguments["glossaryId"] as? Number)?.toLong() ?: throw invalid("glossaryId")
    val terms = arguments["terms"] as? List<Map<String, Any?>> ?: throw invalid("terms")
    if (terms.size > MAX_TERMS) return AgentToolResult("At most $MAX_TERMS terms per call", isError = true)
    val organizationId = enterGlossaryOrganizationAsMaintainer(glossaryId)
    val requests =
      terms.map { term ->
        val request =
          CreateGlossaryTermWithTranslationRequest().apply {
            text = term["text"] as? String ?: throw invalid("terms.text")
            description = term["description"] as? String ?: ""
            flagNonTranslatable = term["translatable"] == false
            flagCaseSensitive = term["caseSensitive"] == true
          }
        val translations =
          (term["translations"] as? Map<String, String?>).orEmpty().map { (tag, text) ->
            UpdateGlossaryTermTranslationRequest().apply {
              languageTag = tag
              this.text = text.orEmpty()
            }
          }
        validator.checkValid(request)
        translations.forEach { validator.checkValid(it) }
        request to translations
      }
    activityHolder.activity = ActivityType.GLOSSARY_TERM_CREATE
    executeInNewTransaction(transactionManager) {
      requests.forEach { (request, translations) ->
        val (term, _) = glossaryTermService.createWithTranslation(organizationId, glossaryId, request)
        translations
          .filter { it.languageTag != term.glossary.baseLanguageTag }
          .forEach { glossaryTermTranslationService.updateOrCreate(term, it) }
      }
    }
    return result(mapOf("created" to requests.size))
  }

  /** Sets up the project and organization holders the way the project interceptor does. */
  private fun enterProject(
    arguments: Map<String, Any?>,
    scopes: Array<Scope>,
    isWrite: Boolean,
  ): ProjectDto {
    val projectId = (arguments["projectId"] as? Number)?.toLong() ?: throw invalid("projectId")
    projectContextService.setup(projectId, scopes, false, isWrite)
    if (isWrite) checkNotReadOnly()
    return projectHolder.project
  }

  /** What `@RequiresOrganizationRole(OWNER)` checks on a project route. */
  private fun checkOrganizationOwner() {
    organizationRoleService.checkUserIsOwnerOrServerAdmin(organizationHolder.organization.id)
  }

  /** What the organization interceptor and `@RequiresOrganizationRole(MAINTAINER)` check on the glossary routes. */
  private fun enterGlossaryOrganizationAsMaintainer(glossaryId: Long): Long {
    val user = authenticationFacade.authenticatedUser
    val organizationId =
      glossaryRepository.findByIdOrNull(glossaryId)?.organizationOwner?.id
        ?: throw NotFoundException(Message.GLOSSARY_NOT_FOUND)
    if (!user.isAdmin() && !organizationRoleService.canUserViewStrictOrPublic(user.id, organizationId)) {
      throw NotFoundException(Message.GLOSSARY_NOT_FOUND)
    }
    organizationRoleService.checkUserIsOwnerOrMaintainerOrServerAdmin(organizationId)
    checkNotReadOnly()
    organizationFeatureGuard.checkFeaturesEnabled(organizationId, arrayOf(Feature.GLOSSARY))
    organizationHolder.organization =
      organizationService.findDto(organizationId) ?: throw NotFoundException(Message.ORGANIZATION_NOT_FOUND)
    return organizationId
  }

  private fun checkNotReadOnly() {
    if (authenticationFacade.isReadOnly) throw PermissionException(Message.OPERATION_NOT_PERMITTED_IN_READ_ONLY_MODE)
  }

  private fun GlossaryTerm.baseText() = translations.find { it.languageTag == glossary.baseLanguageTag }?.text.orEmpty()

  private fun GlossaryTerm.toResultItem() =
    mapOf(
      "glossaryId" to glossary.id,
      "glossaryName" to glossary.name,
      "text" to baseText(),
      "description" to description,
      "translatable" to !flagNonTranslatable,
      "caseSensitive" to flagCaseSensitive,
      "abbreviation" to flagAbbreviation,
      "forbidden" to flagForbiddenTerm,
      "translations" to translations.associate { it.languageTag to it.text },
    )

  private fun result(value: Any) = AgentToolResult(objectMapper.writeValueAsString(value), isError = false)

  private fun invalid(argument: String) = BadRequestException(Message.REQUEST_VALIDATION_ERROR, listOf(argument))

  private fun schema(
    properties: Map<String, Any?>,
    required: List<String>,
  ) = mapOf("type" to "object", "properties" to properties, "required" to required)

  private fun string(description: String) = mapOf("type" to "string", "description" to description)

  private fun number(description: String) = mapOf("type" to "number", "description" to description)

  private fun boolean(description: String) = mapOf("type" to "boolean", "description" to description)

  private fun objectArray(
    description: String,
    properties: Map<String, Any?>,
    required: List<String>,
  ) = mapOf("type" to "array", "description" to description, "items" to schema(properties, required))

  companion object {
    private const val MAX_TERMS = 100
  }
}
