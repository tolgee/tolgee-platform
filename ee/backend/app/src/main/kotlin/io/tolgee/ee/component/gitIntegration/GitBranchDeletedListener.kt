package io.tolgee.ee.component.gitIntegration

import io.tolgee.ee.service.gitIntegration.GitRepositoryConnectionService
import io.tolgee.events.OnBranchSoftDeleted
import org.springframework.context.event.EventListener
import org.springframework.stereotype.Component

/** A Tolgee branch that is deleted is no longer pushed to any repository. */
@Component
class GitBranchDeletedListener(
  private val connectionService: GitRepositoryConnectionService,
) {
  @EventListener
  fun listen(event: OnBranchSoftDeleted) {
    connectionService.removeBranchesOf(event.projectId, event.branchId)
  }
}
