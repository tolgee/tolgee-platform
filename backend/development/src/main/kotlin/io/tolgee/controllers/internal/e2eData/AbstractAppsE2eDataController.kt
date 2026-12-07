package io.tolgee.controllers.internal.e2eData

/** Cleanup must purge test apps first: see [E2eTestAppsRemover]. */
abstract class AbstractAppsE2eDataController(
  private val testAppsRemover: E2eTestAppsRemover,
) : AbstractE2eDataController() {
  override fun cleanup(): Any? {
    testAppsRemover.removeTestApps()
    return super.cleanup()
  }
}
