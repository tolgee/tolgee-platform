package io.tolgee.mcp.tools

import io.tolgee.api.v2.controllers.AiPromptCustomizationFacade
import io.tolgee.api.v2.controllers.LanguagesFacade
import io.tolgee.constants.Message
import io.tolgee.exceptions.NotFoundException
import io.tolgee.mcp.McpRequestContext
import io.tolgee.mcp.McpToolsProvider
import io.tolgee.mcp.buildSpec
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass
import org.springframework.stereotype.Component
import tools.jackson.databind.ObjectMapper

@Component
@ConditionalOnClass(name = ["io.tolgee.ee.api.v2.controllers.AiPromptCustomizationController"])
class AiDescriptionMcpTools(
  private val mcpRequestContext: McpRequestContext,
  private val aiPromptCustomizationFacade: AiPromptCustomizationFacade,
  private val languagesFacade: LanguagesFacade,
  private val objectMapper: ObjectMapper,
) : McpToolsProvider {
  companion object {
    private val controllerClass =
      Class.forName("io.tolgee.ee.api.v2.controllers.AiPromptCustomizationController")
    private val setProjectRequestClass =
      Class.forName("io.tolgee.ee.data.SetProjectPromptCustomizationRequest")
    private val setLanguageRequestClass =
      Class.forName("io.tolgee.ee.data.SetLanguagePromptCustomizationRequest")
  }

  private val getProjectSpec =
    buildSpec(controllerClass, "getPromptProjectCustomization", "get_project_description")
  private val setProjectSpec =
    buildSpec(controllerClass, "setPromptProjectCustomization", "set_project_description", setProjectRequestClass)
  private val listLanguagesSpec =
    buildSpec(controllerClass, "getLanguagePromptCustomizations", "list_language_descriptions")
  private val setLanguageSpec =
    buildSpec(
      controllerClass,
      "setLanguagePromptCustomization",
      "set_language_description",
      setLanguageRequestClass,
      Long::class.javaPrimitiveType!!,
    )

  override fun register(registrar: McpToolRegistrar) {
    registrar.addTool(
      "get_project_description",
      "Get project description",
      McpToolEffect.READ_ONLY,
      "Get the project description the AI translator uses to understand the context of a Tolgee project.",
      toolSchema {
        projectId()
      },
      spec = getProjectSpec,
    ) { request ->
      mcpRequestContext.executeAs(getProjectSpec, request.arguments.getProjectId()) {
        val result = mapOf("description" to aiPromptCustomizationFacade.getProjectDescription())
        textResult(objectMapper.writeValueAsString(result))
      }
    }

    registrar.addTool(
      "set_project_description",
      "Set project description",
      McpToolEffect.IDEMPOTENT_WRITE,
      "Set the project description the AI translator uses to understand the context of a Tolgee project. " +
        "Replaces the current description.",
      toolSchema {
        projectId()
        string(
          "description",
          "The description, at most 2000 characters. Leave out or pass an empty string to clear it.",
        )
      },
      spec = setProjectSpec,
    ) { request ->
      mcpRequestContext.executeAs(setProjectSpec, request.arguments.getProjectId()) {
        val description = request.arguments.getString("description")?.ifEmpty { null }
        val result = mapOf("description" to aiPromptCustomizationFacade.setProjectDescription(description))
        textResult(objectMapper.writeValueAsString(result))
      }
    }

    registrar.addTool(
      "list_language_descriptions",
      "List language descriptions",
      McpToolEffect.READ_ONLY,
      "List the descriptions the AI translator uses to fine tune its results for each language of a Tolgee project. " +
        "Returns all languages except the base language, without paging.",
      toolSchema {
        projectId()
      },
      spec = listLanguagesSpec,
    ) { request ->
      mcpRequestContext.executeAs(listLanguagesSpec, request.arguments.getProjectId()) {
        val result =
          aiPromptCustomizationFacade.getLanguageDescriptions().map {
            mapOf("languageTag" to it.tag, "languageName" to it.name, "description" to it.aiTranslatorPromptDescription)
          }
        textResult(objectMapper.writeValueAsString(result))
      }
    }

    registrar.addTool(
      "set_language_description",
      "Set language description",
      McpToolEffect.IDEMPOTENT_WRITE,
      "Set the description the AI translator uses to fine tune its results for one language of a Tolgee project. " +
        "Replaces the current description.",
      toolSchema {
        projectId()
        string("languageTag", "Tag of the language (e.g. 'de')", required = true)
        string(
          "description",
          "The description, at most 2000 characters. Leave out or pass an empty string to clear it.",
        )
      },
      spec = setLanguageSpec,
    ) { request ->
      mcpRequestContext.executeAs(setLanguageSpec, request.arguments.getProjectId()) {
        val language =
          languagesFacade.findByTag(request.arguments.requireString("languageTag"))
            ?: throw NotFoundException(Message.LANGUAGE_NOT_FOUND)
        val description = request.arguments.getString("description")?.ifEmpty { null }
        val updated = aiPromptCustomizationFacade.setLanguageDescription(language.id, description)
        val result = mapOf("languageTag" to updated.tag, "description" to updated.aiTranslatorPromptDescription)
        textResult(objectMapper.writeValueAsString(result))
      }
    }
  }
}
