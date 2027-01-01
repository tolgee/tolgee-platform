package io.tolgee.ee.api.v2.controllers.glossary

import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import io.tolgee.activity.data.ActivityType
import io.tolgee.api.v2.controllers.glossary.GlossaryActivityFacade
import io.tolgee.configuration.sort.EndpointHandlesSort
import io.tolgee.constants.Feature
import io.tolgee.hateoas.activity.ModifiedEntityModel
import io.tolgee.hateoas.activity.ModifiedEntityModelAssembler
import io.tolgee.hateoas.activity.ProjectActivityModel
import io.tolgee.hateoas.activity.ProjectActivityModelAssembler
import io.tolgee.model.enums.Scope
import io.tolgee.model.views.activity.ModifiedEntityView
import io.tolgee.model.views.activity.ProjectActivityView
import io.tolgee.security.authentication.AllowApiAccess
import io.tolgee.security.authentication.AuthTokenType
import io.tolgee.security.authorization.RequiresFeatures
import io.tolgee.security.authorization.RequiresOrganizationScopes
import org.springdoc.core.annotations.ParameterObject
import org.springframework.data.domain.Pageable
import org.springframework.data.web.PagedResourcesAssembler
import org.springframework.hateoas.PagedModel
import org.springframework.web.bind.annotation.CrossOrigin
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController

@Suppress("SpringJavaInjectionPointsAutowiringInspection")
@RestController
@CrossOrigin(origins = ["*"])
@RequestMapping("/v2/organizations/{organizationId:[0-9]+}/glossary-activity")
@Tag(name = "Glossary")
class GlossaryActivityController(
  private val glossaryActivityFacade: GlossaryActivityFacade,
  private val activityPagedResourcesAssembler: PagedResourcesAssembler<ProjectActivityView>,
  private val modificationResourcesAssembler: PagedResourcesAssembler<ModifiedEntityView>,
  private val projectActivityModelAssembler: ProjectActivityModelAssembler,
  private val modifiedEntityModelAssembler: ModifiedEntityModelAssembler,
) {
  @GetMapping("")
  @Operation(
    summary = "Get glossary activity",
    description = "Lists the changes made to the glossaries of the organization, newest first.",
  )
  @AllowApiAccess(AuthTokenType.ONLY_PAT)
  @RequiresOrganizationScopes([Scope.ORGANIZATION_GLOSSARIES_MANAGE])
  @RequiresFeatures(Feature.GLOSSARY)
  fun getGlossaryActivity(
    @PathVariable organizationId: Long,
    @EndpointHandlesSort
    @ParameterObject pageable: Pageable,
    @RequestParam(required = false) filterType: List<ActivityType>?,
    @RequestParam(required = false) filterGlossaryId: Long?,
  ): PagedModel<ProjectActivityModel> {
    val views = glossaryActivityFacade.getActivity(pageable, filterType, filterGlossaryId)
    return activityPagedResourcesAssembler.toModel(views, projectActivityModelAssembler)
  }

  @GetMapping("/revisions/{revisionId:[0-9]+}/modified-entities")
  @Operation(summary = "Get the entities modified in a glossary activity revision")
  @AllowApiAccess(AuthTokenType.ONLY_PAT)
  @RequiresOrganizationScopes([Scope.ORGANIZATION_GLOSSARIES_MANAGE])
  @RequiresFeatures(Feature.GLOSSARY)
  fun getGlossaryActivityModifiedEntities(
    @PathVariable organizationId: Long,
    @PathVariable revisionId: Long,
    @EndpointHandlesSort
    @ParameterObject pageable: Pageable,
    @RequestParam(required = false) filterEntityClass: List<String>?,
  ): PagedModel<ModifiedEntityModel> {
    val page = glossaryActivityFacade.getModifiedEntities(revisionId, pageable, filterEntityClass)
    return modificationResourcesAssembler.toModel(page, modifiedEntityModelAssembler)
  }
}
