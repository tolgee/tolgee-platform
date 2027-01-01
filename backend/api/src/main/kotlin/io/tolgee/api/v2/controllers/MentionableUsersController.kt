package io.tolgee.api.v2.controllers

import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import io.tolgee.configuration.sort.EndpointHandlesSort
import io.tolgee.hateoas.userAccount.SimpleUserAccountModel
import io.tolgee.hateoas.userAccount.SimpleUserAccountModelAssembler
import io.tolgee.model.UserAccount
import io.tolgee.model.enums.Scope
import io.tolgee.security.ProjectHolder
import io.tolgee.security.authentication.AllowApiAccess
import io.tolgee.security.authorization.RequiresProjectPermissions
import io.tolgee.service.security.SecurityService
import io.tolgee.service.security.UserAccountService
import org.springdoc.core.annotations.ParameterObject
import org.springframework.data.domain.Pageable
import org.springframework.data.web.PagedResourcesAssembler
import org.springframework.hateoas.PagedModel
import org.springframework.web.bind.annotation.CrossOrigin
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController

@Suppress("MVCPathVariableInspection")
@RestController
@CrossOrigin(origins = ["*"])
@RequestMapping(value = ["/v2/projects/{projectId:[0-9]+}/mentionable-users", "/v2/projects/mentionable-users"])
@Tag(name = "Translation Comments")
class MentionableUsersController(
  private val projectHolder: ProjectHolder,
  private val userAccountService: UserAccountService,
  private val securityService: SecurityService,
  private val pagedResourcesAssembler: PagedResourcesAssembler<UserAccount>,
  private val simpleUserAccountModelAssembler: SimpleUserAccountModelAssembler,
) {
  @GetMapping
  @Operation(
    summary = "Get people who can be mentioned",
    description =
      "People with access to the project, and the contributors of a public project. " +
        "Searches by name, and by username for callers who can see project members.",
  )
  @RequiresProjectPermissions([Scope.TRANSLATIONS_COMMENTS_ADD])
  @AllowApiAccess
  fun getMentionableUsers(
    @EndpointHandlesSort
    @ParameterObject pageable: Pageable,
    @RequestParam("search", required = false) search: String?,
  ): PagedModel<SimpleUserAccountModel> {
    val users =
      userAccountService.findMentionable(
        projectId = projectHolder.project.id,
        withContributors = projectHolder.project.public,
        search = search,
        searchUsername = securityService.shouldExposeMemberInfo(),
        pageable = pageable,
      )
    return pagedResourcesAssembler.toModel(users, simpleUserAccountModelAssembler)
  }
}
