package io.tolgee.ee.api.v2.controllers

import io.tolgee.api.mcp.checkValid
import io.tolgee.api.v2.controllers.AiPromptCustomizationFacade
import io.tolgee.dtos.cacheable.LanguageDto
import io.tolgee.ee.data.SetLanguagePromptCustomizationRequest
import io.tolgee.ee.data.SetProjectPromptCustomizationRequest
import io.tolgee.ee.service.AiPromptCustomizationService
import io.tolgee.security.ProjectHolder
import io.tolgee.service.language.LanguageService
import jakarta.validation.Validator
import org.springframework.stereotype.Service

@Service
class AiPromptCustomizationFacadeImpl(
  private val projectHolder: ProjectHolder,
  private val aiPromptCustomizationService: AiPromptCustomizationService,
  private val languageService: LanguageService,
  private val validator: Validator,
) : AiPromptCustomizationFacade {
  override fun getProjectDescription(): String? = projectHolder.project.aiTranslatorPromptDescription

  override fun setProjectDescription(description: String?): String? {
    val dto = SetProjectPromptCustomizationRequest(description)
    validator.checkValid(dto)
    return aiPromptCustomizationService
      .setProjectPromptCustomization(projectHolder.project.id, dto)
      .aiTranslatorPromptDescription
  }

  override fun getLanguageDescriptions(): List<LanguageDto> =
    languageService
      .getProjectLanguages(projectHolder.project.id)
      .filter { !it.base }
      .sortedBy { it.tag }

  override fun setLanguageDescription(
    languageId: Long,
    description: String?,
  ): LanguageDto {
    val dto = SetLanguagePromptCustomizationRequest(description)
    validator.checkValid(dto)
    aiPromptCustomizationService.setLanguagePromptCustomization(projectHolder.project.id, languageId, dto)
    return languageService.get(languageId, projectHolder.project.id)
  }
}
