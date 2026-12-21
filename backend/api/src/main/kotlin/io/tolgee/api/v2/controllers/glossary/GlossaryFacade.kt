package io.tolgee.api.v2.controllers.glossary

import io.tolgee.api.mcp.McpFacade
import io.tolgee.dtos.glossary.GlossaryTermHighlight
import io.tolgee.model.Project
import io.tolgee.model.glossary.Glossary
import io.tolgee.model.glossary.GlossaryTerm
import io.tolgee.model.glossary.GlossaryTermTranslation
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable

/** Works on the organization in OrganizationHolder and, for the project methods, the project in ProjectHolder. */
interface GlossaryFacade : McpFacade {
  fun getPaged(
    pageable: Pageable,
    search: String?,
  ): Page<Glossary>

  fun get(glossaryId: Long): Glossary

  fun getAssignedProjects(glossaryId: Long): Collection<Project>

  fun create(
    name: String,
    baseLanguageTag: String,
    assignedProjectIds: Set<Long>?,
  ): Glossary

  fun update(
    glossaryId: Long,
    name: String,
    baseLanguageTag: String,
    assignedProjectIds: Set<Long>?,
  ): Glossary

  fun delete(glossaryId: Long)

  /** MCP only: REST deletes a glossary together with its terms. */
  fun deleteEmpty(glossaryId: Long)

  fun getTermsWithTranslationsPaged(
    glossaryId: Long,
    pageable: Pageable,
    search: String?,
    languageTags: Set<String>?,
  ): Page<GlossaryTerm>

  /** MCP only: validates the text length, which the REST endpoint does not. */
  fun createTerm(
    glossaryId: Long,
    text: String,
    description: String,
    flagNonTranslatable: Boolean,
    flagCaseSensitive: Boolean,
    flagAbbreviation: Boolean,
    flagForbiddenTerm: Boolean,
  ): Pair<GlossaryTerm, GlossaryTermTranslation?>

  fun updateTerm(
    glossaryId: Long,
    termId: Long,
    text: String?,
    description: String?,
    flagNonTranslatable: Boolean?,
    flagCaseSensitive: Boolean?,
    flagAbbreviation: Boolean?,
    flagForbiddenTerm: Boolean?,
  ): Pair<GlossaryTerm, GlossaryTermTranslation?>

  fun deleteTerms(
    glossaryId: Long,
    termIds: Set<Long>,
  )

  /** MCP only: validates the text length, which the REST endpoint does not. */
  fun setTermTranslation(
    glossaryId: Long,
    termId: Long,
    languageTag: String,
    text: String,
  ): GlossaryTermTranslation?

  fun getAssignedToProject(): List<Glossary>

  fun getHighlights(
    text: String,
    languageTag: String,
  ): Set<GlossaryTermHighlight>
}
