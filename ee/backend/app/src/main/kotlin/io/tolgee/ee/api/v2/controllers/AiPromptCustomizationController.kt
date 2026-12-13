package io.tolgee.ee.api.v2.controllers

import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import io.tolgee.api.v2.controllers.AiPromptCustomizationFacade
import io.tolgee.ee.api.v2.hateoas.assemblers.LanguageAiPromptCustomizationModelAssembler
import io.tolgee.ee.data.SetLanguagePromptCustomizationRequest
import io.tolgee.ee.data.SetProjectPromptCustomizationRequest
import io.tolgee.hateoas.aiPtomptCustomization.LanguageAiPromptCustomizationModel
import io.tolgee.hateoas.aiPtomptCustomization.ProjectAiPromptCustomizationModel
import io.tolgee.model.enums.Scope
import io.tolgee.openApiDocs.OpenApiEeExtension
import io.tolgee.security.authentication.AllowApiAccess
import io.tolgee.security.authorization.RequiresProjectPermissions
import io.tolgee.security.authorization.UseDefaultPermissions
import jakarta.validation.Valid
import org.springframework.hateoas.CollectionModel
import org.springframework.web.bind.annotation.CrossOrigin
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@RestController
@CrossOrigin(origins = ["*"])
@RequestMapping("/v2/")
@Suppress("MVCPathVariableInspection")
@Tag(name = "AI Customization")
@OpenApiEeExtension
class AiPromptCustomizationController(
  private val aiPromptCustomizationFacade: AiPromptCustomizationFacade,
  private val languageAiPromptCustomizationModelAssembler: LanguageAiPromptCustomizationModelAssembler,
) {
  @GetMapping("projects/{projectId:[0-9]+}/ai-prompt-customization")
  @Operation(summary = "Returns project level prompt customization")
  @UseDefaultPermissions
  @AllowApiAccess
  fun getPromptProjectCustomization(): ProjectAiPromptCustomizationModel {
    return ProjectAiPromptCustomizationModel(aiPromptCustomizationFacade.getProjectDescription())
  }

  @PutMapping("projects/{projectId:[0-9]+}/ai-prompt-customization")
  @Operation(summary = "Sets project level prompt customization")
  @RequiresProjectPermissions(scopes = [Scope.PROJECT_EDIT])
  @AllowApiAccess
  fun setPromptProjectCustomization(
    @Valid @RequestBody dto: SetProjectPromptCustomizationRequest,
  ): ProjectAiPromptCustomizationModel {
    return ProjectAiPromptCustomizationModel(aiPromptCustomizationFacade.setProjectDescription(dto.description))
  }

  @PutMapping("projects/{projectId:[0-9]+}/languages/{languageId:[0-9]+}/ai-prompt-customization")
  @Operation(summary = "Sets language level prompt customization")
  @RequiresProjectPermissions(scopes = [Scope.PROJECT_EDIT, Scope.LANGUAGES_EDIT])
  @AllowApiAccess
  fun setLanguagePromptCustomization(
    @Valid @RequestBody dto: SetLanguagePromptCustomizationRequest,
    @PathVariable languageId: Long,
  ): LanguageAiPromptCustomizationModel {
    return languageAiPromptCustomizationModelAssembler.toModel(
      aiPromptCustomizationFacade.setLanguageDescription(languageId, dto.description),
    )
  }

  @GetMapping("projects/{projectId:[0-9]+}/language-ai-prompt-customizations")
  @Operation(summary = "Returns language level prompt customization")
  @RequiresProjectPermissions(scopes = [Scope.PROJECT_EDIT, Scope.LANGUAGES_EDIT])
  @AllowApiAccess
  fun getLanguagePromptCustomizations(): CollectionModel<LanguageAiPromptCustomizationModel> {
    return languageAiPromptCustomizationModelAssembler.toCollectionModel(
      aiPromptCustomizationFacade.getLanguageDescriptions(),
    )
  }
}
