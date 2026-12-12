package io.tolgee.ee.api.v2.controllers.glossary

import io.tolgee.activity.ActivityService
import io.tolgee.activity.data.ActivityType
import io.tolgee.api.v2.controllers.glossary.GlossaryActivityFacade
import io.tolgee.api.v2.controllers.glossary.GlossaryActivityFacade.Companion.TYPES
import io.tolgee.constants.Message
import io.tolgee.exceptions.BadRequestException
import io.tolgee.model.glossary.Glossary
import io.tolgee.model.views.activity.ModifiedEntityView
import io.tolgee.model.views.activity.ProjectActivityView
import io.tolgee.security.OrganizationHolder
import org.springframework.data.domain.Page
import org.springframework.data.domain.PageRequest
import org.springframework.data.domain.Pageable
import org.springframework.stereotype.Service

@Service
class GlossaryActivityFacadeImpl(
  private val activityService: ActivityService,
  private val organizationHolder: OrganizationHolder,
) : GlossaryActivityFacade {
  override fun getActivity(
    pageable: Pageable,
    types: List<ActivityType>?,
    glossaryId: Long?,
  ): Page<ProjectActivityView> {
    if (types != null && !TYPES.containsAll(types)) {
      throw BadRequestException(Message.REQUEST_VALIDATION_ERROR, listOf("type"))
    }
    return activityService.findOrganizationActivity(
      organizationId = organizationHolder.organization.id,
      types = types?.ifEmpty { null } ?: TYPES,
      entityClass = Glossary::class.simpleName!!,
      entityId = glossaryId,
      pageable = unsorted(pageable),
    )
  }

  override fun getModifiedEntities(
    revisionId: Long,
    pageable: Pageable,
    filterEntityClass: List<String>?,
  ): Page<ModifiedEntityView> =
    activityService.getOrganizationRevisionModifications(
      organizationId = organizationHolder.organization.id,
      revisionId = revisionId,
      types = TYPES,
      pageable = unsorted(pageable),
      filterEntityClass = filterEntityClass,
    )

  private fun unsorted(pageable: Pageable) = PageRequest.of(pageable.pageNumber, pageable.pageSize)
}
