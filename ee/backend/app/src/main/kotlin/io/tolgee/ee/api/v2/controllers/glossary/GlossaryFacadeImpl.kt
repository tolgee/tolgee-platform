package io.tolgee.ee.api.v2.controllers.glossary

import io.tolgee.api.mcp.checkValid
import io.tolgee.api.v2.controllers.glossary.GlossaryFacade
import io.tolgee.constants.Message
import io.tolgee.dtos.glossary.GlossaryTermHighlight
import io.tolgee.ee.data.glossary.CreateGlossaryRequest
import io.tolgee.ee.data.glossary.CreateGlossaryTermWithTranslationRequest
import io.tolgee.ee.data.glossary.GlossaryHighlightsRequest
import io.tolgee.ee.data.glossary.UpdateGlossaryRequest
import io.tolgee.ee.data.glossary.UpdateGlossaryTermTranslationRequest
import io.tolgee.ee.data.glossary.UpdateGlossaryTermWithTranslationRequest
import io.tolgee.ee.service.glossary.GlossaryService
import io.tolgee.ee.service.glossary.GlossaryTermService
import io.tolgee.ee.service.glossary.GlossaryTermTranslationService
import io.tolgee.exceptions.BadRequestException
import io.tolgee.model.Project
import io.tolgee.model.glossary.Glossary
import io.tolgee.model.glossary.GlossaryTerm
import io.tolgee.model.glossary.GlossaryTermTranslation
import io.tolgee.security.OrganizationHolder
import io.tolgee.security.ProjectHolder
import jakarta.validation.Validator
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.stereotype.Service

@Service
class GlossaryFacadeImpl(
  private val glossaryService: GlossaryService,
  private val glossaryTermService: GlossaryTermService,
  private val glossaryTermTranslationService: GlossaryTermTranslationService,
  private val organizationHolder: OrganizationHolder,
  private val projectHolder: ProjectHolder,
  private val validator: Validator,
) : GlossaryFacade {
  private val organizationId get() = organizationHolder.organization.id

  override fun getPaged(
    pageable: Pageable,
    search: String?,
  ): Page<Glossary> = glossaryService.findAllPaged(organizationId, pageable, search)

  override fun get(glossaryId: Long): Glossary = glossaryService.get(organizationId, glossaryId)

  override fun getAssignedProjects(glossaryId: Long): Collection<Project> =
    glossaryService.getAssignedProjectsForCurrentUser(get(glossaryId))

  override fun create(
    name: String,
    baseLanguageTag: String,
    assignedProjectIds: Set<Long>?,
  ): Glossary {
    val dto =
      CreateGlossaryRequest().also {
        it.name = name
        it.baseLanguageTag = baseLanguageTag
        it.assignedProjectIds = assignedProjectIds?.toMutableSet()
      }
    validator.checkValid(dto)
    return glossaryService.create(organizationHolder.organizationEntity, dto)
  }

  override fun update(
    glossaryId: Long,
    name: String,
    baseLanguageTag: String,
    assignedProjectIds: Set<Long>?,
  ): Glossary {
    val dto =
      UpdateGlossaryRequest().also {
        it.name = name
        it.baseLanguageTag = baseLanguageTag
        it.assignedProjectIds = assignedProjectIds?.toMutableSet()
      }
    validator.checkValid(dto)
    return glossaryService.update(organizationId, glossaryId, dto)
  }

  override fun delete(glossaryId: Long) = glossaryService.delete(organizationId, glossaryId)

  override fun deleteEmpty(glossaryId: Long) {
    if (glossaryTermService.hasTerms(get(glossaryId))) {
      throw BadRequestException(Message.GLOSSARY_NOT_EMPTY)
    }
    delete(glossaryId)
  }

  override fun getTermsWithTranslationsPaged(
    glossaryId: Long,
    pageable: Pageable,
    search: String?,
    languageTags: Set<String>?,
  ): Page<GlossaryTerm> =
    glossaryTermService.findAllWithTranslationsPaged(organizationId, glossaryId, pageable, search, languageTags)

  override fun createTerm(
    glossaryId: Long,
    text: String,
    description: String,
    flagNonTranslatable: Boolean,
    flagCaseSensitive: Boolean,
    flagAbbreviation: Boolean,
    flagForbiddenTerm: Boolean,
  ): Pair<GlossaryTerm, GlossaryTermTranslation?> {
    val dto =
      CreateGlossaryTermWithTranslationRequest().also {
        it.text = text
        it.description = description
        it.flagNonTranslatable = flagNonTranslatable
        it.flagCaseSensitive = flagCaseSensitive
        it.flagAbbreviation = flagAbbreviation
        it.flagForbiddenTerm = flagForbiddenTerm
      }
    validator.checkValid(dto)
    return glossaryTermService.createWithTranslation(organizationId, glossaryId, dto)
  }

  override fun updateTerm(
    glossaryId: Long,
    termId: Long,
    text: String?,
    description: String?,
    flagNonTranslatable: Boolean?,
    flagCaseSensitive: Boolean?,
    flagAbbreviation: Boolean?,
    flagForbiddenTerm: Boolean?,
  ): Pair<GlossaryTerm, GlossaryTermTranslation?> {
    val dto =
      UpdateGlossaryTermWithTranslationRequest().also {
        it.text = text
        it.description = description
        it.flagNonTranslatable = flagNonTranslatable
        it.flagCaseSensitive = flagCaseSensitive
        it.flagAbbreviation = flagAbbreviation
        it.flagForbiddenTerm = flagForbiddenTerm
      }
    validator.checkValid(dto)
    return glossaryTermService.updateWithTranslation(organizationId, glossaryId, termId, dto)
  }

  override fun deleteTerms(
    glossaryId: Long,
    termIds: Set<Long>,
  ) = glossaryTermService.deleteMultiple(organizationId, glossaryId, termIds)

  override fun setTermTranslation(
    glossaryId: Long,
    termId: Long,
    languageTag: String,
    text: String,
  ): GlossaryTermTranslation? {
    val dto =
      UpdateGlossaryTermTranslationRequest().also {
        it.languageTag = languageTag
        it.text = text
      }
    validator.checkValid(dto)
    val term = glossaryTermService.get(organizationId, glossaryId, termId)
    return glossaryTermTranslationService.updateOrCreate(term, dto)
  }

  override fun getAssignedToProject(): List<Glossary> {
    val project = projectHolder.project
    return glossaryService.findAssignedToProject(project.organizationOwnerId, project.id)
  }

  override fun getHighlights(
    text: String,
    languageTag: String,
  ): Set<GlossaryTermHighlight> {
    validator.checkValid(GlossaryHighlightsRequest(languageTag, text))
    val project = projectHolder.project
    return glossaryTermService.getHighlights(project.organizationOwnerId, project.id, text, languageTag)
  }
}
