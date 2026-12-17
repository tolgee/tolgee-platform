package io.tolgee.ee.service.accountSecurity

import io.tolgee.ee.service.connectedApps.ConnectedAppService
import io.tolgee.service.security.UserSessionService
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class AccountRevocationService(
  private val userSessionService: UserSessionService,
  private val connectedAppService: ConnectedAppService,
) {
  @Transactional
  fun revokeOtherSessionsAndDisconnectApps(
    userAccountId: Long,
    currentDeviceId: String?,
    revokedById: Long,
  ) {
    userSessionService.revokeAllOthers(
      userAccountId = userAccountId,
      currentDeviceId = currentDeviceId,
      revokedById = revokedById,
    )
    connectedAppService.disconnectAll(userAccountId)
  }
}
