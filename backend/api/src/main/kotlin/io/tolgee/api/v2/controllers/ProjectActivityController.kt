/*
 * Copyright (c) 2020. Tolgee
 */

package io.tolgee.api.v2.controllers

import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.Parameter
import io.swagger.v3.oas.annotations.media.ExampleObject
import io.swagger.v3.oas.annotations.tags.Tag
import io.tolgee.activity.ActivityService
import io.tolgee.activity.data.ActivityType
import io.tolgee.configuration.sort.AllowedSort
import io.tolgee.constants.Feature
import io.tolgee.exceptions.NotFoundException
import io.tolgee.hateoas.activity.ModifiedEntityModel
import io.tolgee.hateoas.activity.ModifiedEntityModelAssembler
import io.tolgee.hateoas.activity.ProjectActivityModel
import io.tolgee.hateoas.activity.ProjectActivityModelAssembler
import io.tolgee.model.enums.Scope
import io.tolgee.model.views.activity.ModifiedEntityView
import io.tolgee.model.views.activity.ProjectActivityView
import io.tolgee.security.ProjectHolder
import io.tolgee.security.authentication.AllowApiAccess
import io.tolgee.security.authorization.RequiresProjectPermissions
import io.tolgee.security.ratelimit.RateLimitService
import io.tolgee.service.branching.BranchService
import io.tolgee.service.contributor.CommunityStatsService
import io.tolgee.service.project.ProjectFeatureGuard
import io.tolgee.service.security.SecurityService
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

@Suppress("MVCPathVariableInspection", "SpringJavaInjectionPointsAutowiringInspection")
@RestController
@CrossOrigin(origins = ["*"])
@RequestMapping(value = ["/v2/projects/{projectId:[0-9]+}/activity", "/v2/projects/activity"])
@Tag(name = "Projects")
class ProjectActivityController(
  private val activityService: ActivityService,
  private val projectHolder: ProjectHolder,
  private val activityPagedResourcesAssembler: PagedResourcesAssembler<ProjectActivityView>,
  private val modificationResourcesAssembler: PagedResourcesAssembler<ModifiedEntityView>,
  private val projectActivityModelAssembler: ProjectActivityModelAssembler,
  private val modifiedEntityModelAssembler: ModifiedEntityModelAssembler,
  private val branchService: BranchService,
  private val projectFeatureGuard: ProjectFeatureGuard,
  private val rateLimitService: RateLimitService,
  private val securityService: SecurityService,
) {
  @Operation(
    summary = "Get project activity",
    description =
      "With `activity-contributions.view` alone, which is what a public project gives everyone, only translation " +
        "work is listed: translating, changing translation states, commenting, suggesting and edits made in the " +
        "key dialog. " +
        "`activity.view` lists activity of all types.",
  )
  @GetMapping("")
  @RequiresProjectPermissions([Scope.ACTIVITY_CONTRIBUTIONS_VIEW])
  @AllowApiAccess
  fun getActivity(
    @AllowedSort("timestamp", "type")
    @ParameterObject pageable: Pageable,
    @RequestParam(required = false) branch: String? = null,
  ): PagedModel<ProjectActivityModel> {
    rateLimitService.checkActivityRateLimit("activity")
    projectFeatureGuard.checkIfUsed(Feature.BRANCHING, branch)
    val views =
      activityService.findProjectActivity(
        projectId = projectHolder.project.id,
        pageable = pageable,
        branchName = branch,
        types = typesVisibleToViewer(),
        viewLanguageIds = viewLanguageIds(),
      )
    return activityPagedResourcesAssembler.toModel(views, projectActivityModelAssembler)
  }

  @Operation(summary = "Get one revision data")
  @GetMapping("/revisions/{revisionId}")
  @RequiresProjectPermissions([Scope.ACTIVITY_CONTRIBUTIONS_VIEW])
  @AllowApiAccess
  fun getSingleRevision(
    @PathVariable revisionId: Long,
    @RequestParam(required = false) branch: String? = null,
  ): ProjectActivityModel {
    projectFeatureGuard.checkIfUsed(Feature.BRANCHING, branch)
    checkRevisionVisibleToViewer(revisionId)
    val views =
      activityService.findProjectActivity(
        projectId = projectHolder.project.id,
        revisionId = revisionId,
        branchName = branch,
        viewLanguageIds = viewLanguageIds(),
      )
        ?: throw NotFoundException()
    return projectActivityModelAssembler.toModel(views)
  }

  @Operation(summary = "Get modified entities in revision")
  @GetMapping("/revisions/{revisionId}/modified-entities")
  @RequiresProjectPermissions([Scope.ACTIVITY_CONTRIBUTIONS_VIEW])
  @AllowApiAccess
  fun getModifiedEntitiesByRevision(
    @AllowedSort("entityClass", "entityId")
    @ParameterObject pageable: Pageable,
    @PathVariable revisionId: Long,
    @Parameter(
      description = "Filters results by specific entity class",
      examples = [ExampleObject(value = "Key"), ExampleObject(value = "Translation")],
    )
    @RequestParam(required = false)
    filterEntityClass: List<String>?,
    @RequestParam(required = false)
    branch: String? = null,
  ): PagedModel<ModifiedEntityModel> {
    projectFeatureGuard.checkIfUsed(Feature.BRANCHING, branch)
    checkRevisionVisibleToViewer(revisionId)
    val page =
      activityService.getRevisionModifications(
        projectId = projectHolder.project.id,
        revisionId,
        pageable,
        filterEntityClass,
        branch,
        viewLanguageIds(),
      )
    return modificationResourcesAssembler.toModel(page, modifiedEntityModelAssembler)
  }

  private fun checkRevisionVisibleToViewer(revisionId: Long) {
    if (!activityService.isRevisionVisibleInLanguages(revisionId, viewLanguageIds())) throw NotFoundException()
    if (viewerSeesAllActivity()) return
    val type = activityService.findRevisionType(projectHolder.project.id, revisionId)
    if (type !in CommunityStatsService.CONTRIBUTION_TYPES) throw NotFoundException()
  }

  private fun typesVisibleToViewer(): List<ActivityType> {
    if (viewerSeesAllActivity()) return ActivityType.entries
    return CommunityStatsService.CONTRIBUTION_TYPES
  }

  private fun viewLanguageIds(): Set<Long>? = securityService.getViewLanguageRestriction(projectHolder.project.id)

  private fun viewerSeesAllActivity(): Boolean = securityService.currentPermittedScopesContain(Scope.ACTIVITY_VIEW)
}
