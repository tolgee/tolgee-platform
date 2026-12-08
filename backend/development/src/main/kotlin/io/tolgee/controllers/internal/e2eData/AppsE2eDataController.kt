package io.tolgee.controllers.internal.e2eData

import io.tolgee.controllers.internal.InternalController
import io.tolgee.development.testDataBuilder.builders.TestDataBuilder
import io.tolgee.development.testDataBuilder.data.AppsTestData
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import tools.jackson.databind.ObjectMapper

@InternalController(["internal/e2e-data/apps"])
class AppsE2eDataController(
  testAppsRemover: E2eTestAppsRemover,
  private val manifestHost: E2eAppManifestHost,
  private val objectMapper: ObjectMapper,
) : AbstractAppsE2eDataController(testAppsRemover) {
  override val testData: TestDataBuilder
    get() = AppsTestData().root

  @PutMapping("/manifest-host/{key}")
  fun hostManifest(
    @PathVariable key: String,
    @RequestBody request: HostManifestRequest,
  ): ResponseEntity<Any> {
    val appId = parseAppId(request.manifest)
    if (appId != null && !appId.startsWith(E2eTestAppsRemover.TEST_APP_ID_PREFIX)) {
      return ResponseEntity.badRequest().body(
        mapOf(
          "error" to "manifest id must start with \"${E2eTestAppsRemover.TEST_APP_ID_PREFIX}\", " +
            "or /clean cannot remove the registered app",
        ),
      )
    }
    return ResponseEntity.ok(manifestHost.put(key, request.manifest, request.lifecycleStatus))
  }

  @PutMapping("/manifest-host/{key}/page")
  fun hostAppPage(
    @PathVariable key: String,
    @RequestBody request: HostAppPageRequest,
  ) {
    manifestHost.putPage(key, request.html)
  }

  @GetMapping("/manifest-host/{key}/messages")
  fun getAppMessages(
    @PathVariable key: String,
  ): Map<String, List<String>> {
    return mapOf("messages" to manifestHost.messagesFor(key))
  }

  @DeleteMapping("/manifest-host")
  fun resetManifestHost() {
    manifestHost.reset()
  }

  private fun parseAppId(manifest: String): String? {
    return try {
      objectMapper.readTree(manifest).get("id")?.asString()
    } catch (e: Exception) {
      null
    }
  }

  data class HostManifestRequest(
    val manifest: String,
    val lifecycleStatus: Int = 200,
  )

  data class HostAppPageRequest(
    val html: String,
  )
}
