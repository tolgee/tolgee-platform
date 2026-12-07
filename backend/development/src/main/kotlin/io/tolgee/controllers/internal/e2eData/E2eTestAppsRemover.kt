package io.tolgee.controllers.internal.e2eData

import io.tolgee.repository.apps.AppRepository
import io.tolgee.service.apps.AppOwnerRemovalService
import org.springframework.stereotype.Component

/**
 * Organizations are soft-deleted on clean, which leaves their registered apps counting against
 * the server-wide apps limit; without removing them here, repeated runs run out of it.
 */
@Component
class E2eTestAppsRemover(
  private val appRepository: AppRepository,
  private val appOwnerRemovalService: AppOwnerRemovalService,
) {
  fun removeTestApps() {
    appRepository
      .findAll()
      .filter { it.appId.startsWith(TEST_APP_ID_PREFIX) }
      .forEach { appOwnerRemovalService.removeEverywhere(it.id) }
  }

  companion object {
    const val TEST_APP_ID_PREFIX = "e2e-"
  }
}
