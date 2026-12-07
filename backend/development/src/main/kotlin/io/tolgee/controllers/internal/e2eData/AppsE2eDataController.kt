package io.tolgee.controllers.internal.e2eData

import io.tolgee.controllers.internal.InternalController
import io.tolgee.development.testDataBuilder.builders.TestDataBuilder
import io.tolgee.development.testDataBuilder.data.AppsTestData
import io.tolgee.repository.apps.AppRepository
import io.tolgee.service.apps.AppOwnerRemovalService
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody

@InternalController(["internal/e2e-data/apps"])
class AppsE2eDataController(
  private val appRepository: AppRepository,
  private val appOwnerRemovalService: AppOwnerRemovalService,
) : AbstractE2eDataController() {
  override val testData: TestDataBuilder
    get() = AppsTestData().root

  /**
   * Organizations are soft-deleted on clean, which leaves their registered apps counting against
   * the server-wide apps limit; without removing them here, repeated runs run out of it.
   */
  @GetMapping(value = ["/clean"])
  override fun cleanup(): Any? {
    appRepository
      .findAll()
      .filter { it.appId.startsWith(TEST_APP_ID_PREFIX) }
      .forEach { appOwnerRemovalService.removeEverywhere(it.id) }
    return super.cleanup()
  }

  @PutMapping("/manifest-host/{key}")
  fun hostManifest(
    @PathVariable key: String,
    @RequestBody request: HostManifestRequest,
  ): E2eAppManifestHost.HostedManifest {
    return manifestHost.put(key, request.manifest, request.lifecycleStatus)
  }

  @DeleteMapping("/manifest-host")
  fun resetManifestHost() {
    manifestHost.reset()
  }

  data class HostManifestRequest(
    val manifest: String,
    val lifecycleStatus: Int = 200,
  )

  companion object {
    private const val TEST_APP_ID_PREFIX = "e2e-"
    private val manifestHost = E2eAppManifestHost()
  }
}
