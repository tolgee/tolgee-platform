package io.tolgee.api.v2.controllers.glossary

import io.tolgee.activity.data.ActivityType
import io.tolgee.api.mcp.McpFacade
import io.tolgee.model.views.activity.ModifiedEntityView
import io.tolgee.model.views.activity.ProjectActivityView
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable

/** Works on the organization in OrganizationHolder. */
interface GlossaryActivityFacade : McpFacade {
  fun getActivity(
    pageable: Pageable,
    types: List<ActivityType>?,
    glossaryId: Long?,
  ): Page<ProjectActivityView>

  fun getModifiedEntities(
    revisionId: Long,
    pageable: Pageable,
    filterEntityClass: List<String>?,
  ): Page<ModifiedEntityView>

  companion object {
    /**
     * An allowlist: other organization-level activity (shared translation memories) is gated by other features
     * and must not be readable here.
     */
    val TYPES =
      listOf(
        ActivityType.GLOSSARY_CREATE,
        ActivityType.GLOSSARY_UPDATE,
        ActivityType.GLOSSARY_DELETE,
        ActivityType.GLOSSARY_IMPORT,
        ActivityType.GLOSSARY_TERM_CREATE,
        ActivityType.GLOSSARY_TERM_UPDATE,
        ActivityType.GLOSSARY_TERM_DELETE,
        ActivityType.GLOSSARY_TERM_TRANSLATION_UPDATE,
      )
  }
}
