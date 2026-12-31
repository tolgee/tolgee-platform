package io.tolgee.service

import io.tolgee.AbstractSpringTest
import io.tolgee.development.testDataBuilder.data.LanguagePermissionsTestData
import io.tolgee.fixtures.waitFor
import io.tolgee.model.enums.Scope
import io.tolgee.testing.assert
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.boot.test.context.SpringBootTest
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit

@SpringBootTest
class LanguageConcurrentDeletePermissionTest : AbstractSpringTest() {
  lateinit var testData: LanguagePermissionsTestData

  @BeforeEach
  fun setup() {
    testData = LanguagePermissionsTestData()
    testData.useFrenchBaseLanguage()
    testDataService.saveTestData(testData.root)
  }

  @AfterEach
  fun cleanup() {
    testDataService.cleanTestData(testData.root)
  }

  @Test
  fun `removes view scope when both permitted languages are deleted concurrently`() {
    lateinit var secondDeletion: CompletableFuture<Void>

    executeInNewTransaction {
      languageService.deleteLanguage(testData.englishLanguage.id)
      entityManager.flush()

      val secondBackendPid = CompletableFuture<Int>()
      secondDeletion = deleteGermanInAnotherTransaction(reportBackendPidTo = secondBackendPid)
      val pid = secondBackendPid.get(10, TimeUnit.SECONDS)
      waitFor(timeout = 30000, pollTime = 50) { secondDeletion.isDone || isBlocked(pid) }
    }
    secondDeletion.get(30, TimeUnit.SECONDS)

    val permissions =
      permissionService
        .getProjectPermissionData(testData.project.id, testData.viewScopeBothLangsUser.id)
        .computedPermissions
    permissions.viewLanguageIds.assert.isEmpty()
    permissions.expandedScopes.assert.containsExactly(Scope.KEYS_VIEW)
  }

  private fun deleteGermanInAnotherTransaction(reportBackendPidTo: CompletableFuture<Int>): CompletableFuture<Void> =
    CompletableFuture.runAsync {
      executeInNewTransaction {
        reportBackendPidTo.complete(
          entityManager.createNativeQuery("select pg_backend_pid()").singleResult as Int,
        )
        loadPermissionToPersistenceContext()
        languageService.deleteLanguage(testData.germanLanguage.id)
      }
    }

  private fun loadPermissionToPersistenceContext() {
    permissionService.findPermissionNonCached(testData.project.id, testData.viewScopeBothLangsUser.id).assert.isNotNull
  }

  private fun isBlocked(backendPid: Int): Boolean =
    entityManager
      .createNativeQuery("select cardinality(pg_blocking_pids(:pid)) > 0")
      .setParameter("pid", backendPid)
      .singleResult as Boolean
}
