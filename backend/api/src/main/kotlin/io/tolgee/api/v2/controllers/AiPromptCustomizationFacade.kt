package io.tolgee.api.v2.controllers

import io.tolgee.api.mcp.McpFacade
import io.tolgee.dtos.cacheable.LanguageDto

interface AiPromptCustomizationFacade : McpFacade {
  fun getProjectDescription(): String?

  fun setProjectDescription(description: String?): String?

  fun getLanguageDescriptions(): List<LanguageDto>

  fun setLanguageDescription(
    languageId: Long,
    description: String?,
  ): LanguageDto
}
