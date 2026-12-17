package io.tolgee.ee.service.connectedApps

import io.tolgee.component.CurrentDateProvider
import io.tolgee.model.oauth2.OAuth2Grant
import io.tolgee.repository.oauth2.OAuth2GrantRepository
import io.tolgee.security.oauth2.OAuth2AuthorizationService
import io.tolgee.security.oauth2.OAuth2ClientRegistry
import io.tolgee.service.project.ProjectService
import org.springframework.data.domain.Page
import org.springframework.data.domain.PageImpl
import org.springframework.data.domain.Pageable
import org.springframework.stereotype.Service

@Service
class ConnectedAppService(
  private val grantRepository: OAuth2GrantRepository,
  private val clientRegistry: OAuth2ClientRegistry,
  private val projectService: ProjectService,
  private val oauth2AuthorizationService: OAuth2AuthorizationService,
  private val currentDateProvider: CurrentDateProvider,
) {
  fun find(
    userAccountId: Long,
    pageable: Pageable,
  ): Page<ConnectedAppView> {
    val page = grantRepository.findConnected(userAccountId, currentDateProvider.date, pageable)
    return PageImpl(toViews(page.content), pageable, page.totalElements)
  }

  fun revoke(
    id: Long,
    userAccountId: Long,
  ) = oauth2AuthorizationService.revokeOwnGrant(id, userAccountId)

  fun disconnectAll(userAccountId: Long): Int = oauth2AuthorizationService.disconnectAllForUser(userAccountId)

  private fun toViews(grants: List<OAuth2Grant>): List<ConnectedAppView> {
    val boundIds = grants.mapNotNull { it.boundProjectIds() }.flatten().toSet()
    val names = projectService.findAll(boundIds).associate { it.id to it.name }
    return grants.map { grant ->
      val ids = grant.boundProjectIds()
      ConnectedAppView(
        grant = grant,
        clientName = clientRegistry.findForExistingGrant(grant.clientId)?.name ?: grant.clientId,
        allProjects = ids == null,
        projects = ids.orEmpty().map { ConnectedAppProject(it, names[it] ?: it.toString()) },
      )
    }
  }
}
