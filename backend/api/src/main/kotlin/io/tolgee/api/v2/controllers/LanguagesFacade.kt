package io.tolgee.api.v2.controllers

import io.tolgee.api.mcp.McpFacade
import io.tolgee.api.mcp.checkValid
import io.tolgee.component.LanguageValidator
import io.tolgee.constants.Message
import io.tolgee.dtos.cacheable.LanguageDto
import io.tolgee.dtos.request.LanguageRequest
import io.tolgee.dtos.request.language.LanguageFilters
import io.tolgee.exceptions.NotFoundException
import io.tolgee.model.Language
import io.tolgee.security.ProjectHolder
import io.tolgee.service.language.LanguageService
import jakarta.validation.Validator
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.stereotype.Service

@Service
class LanguagesFacade(
  private val languageService: LanguageService,
  private val languageValidator: LanguageValidator,
  private val projectHolder: ProjectHolder,
  private val validator: Validator,
) : McpFacade {
  fun getPaged(
    pageable: Pageable,
    filters: LanguageFilters?,
  ): Page<LanguageDto> = languageService.getPaged(projectHolder.project.id, pageable, filters)

  fun findByTag(tag: String): LanguageDto? = languageService.findByTag(tag, projectHolder.project.id)

  fun getByTag(tag: String): LanguageDto = findByTag(tag) ?: throw NotFoundException(Message.LANGUAGE_NOT_FOUND, tag)

  /** @throws NotFoundException naming every tag that is not a language of the project */
  fun getByTags(tags: List<String>): List<LanguageDto> {
    val languages = tags.associateWith { findByTag(it) }
    val notFound = languages.filterValues { it == null }.keys
    if (notFound.isNotEmpty()) throw NotFoundException(Message.LANGUAGE_NOT_FOUND, notFound.toList())
    return languages.values.filterNotNull()
  }

  fun createLanguage(dto: LanguageRequest): Language {
    validator.checkValid(dto)
    val project = projectHolder.projectEntity
    languageValidator.validateCreate(dto, project)
    return languageService.createLanguage(dto, project)
  }
}
