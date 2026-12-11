package io.tolgee.ee.api.v2.controllers.branching.modifications

import io.tolgee.constants.Feature
import io.tolgee.ee.component.PublicEnabledFeaturesProvider
import io.tolgee.fixtures.BranchModificationTestBase
import io.tolgee.fixtures.andIsOk
import io.tolgee.model.enums.Scope
import io.tolgee.testing.annotations.ProjectApiKeyAuthTestMethod
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.http.MediaType
import org.springframework.mock.web.MockMultipartFile

@Suppress("SpringJavaInjectionPointsAutowiringInspection")
class ImportBranchModificationTest : BranchModificationTestBase() {
  @Autowired
  lateinit var enabledFeaturesProvider: PublicEnabledFeaturesProvider

  @BeforeEach
  override fun setup() {
    super.setup()
    enabledFeaturesProvider.forceEnabled = setOf(Feature.BRANCHING)
  }

  @ProjectApiKeyAuthTestMethod(scopes = [Scope.TRANSLATIONS_EDIT, Scope.KEYS_CREATE])
  @Test
  fun `forbid single step import to protected branch without protected scope`() {
    expectForbidden { singleStepImport(protectedBranchName) }
  }

  @ProjectApiKeyAuthTestMethod(scopes = [Scope.TRANSLATIONS_EDIT, Scope.KEYS_CREATE, Scope.BRANCH_PROTECTED_MODIFY])
  @Test
  fun `allow single step import to protected branch with protected scope`() {
    expectOk { singleStepImport(protectedBranchName) }
  }

  @ProjectApiKeyAuthTestMethod(scopes = [Scope.TRANSLATIONS_EDIT, Scope.KEYS_CREATE])
  @Test
  fun `allow single step import to non-protected branch`() {
    expectOk { singleStepImport(mainBranchName) }
  }

  @ProjectApiKeyAuthTestMethod(scopes = [Scope.TRANSLATIONS_EDIT, Scope.KEYS_CREATE])
  @Test
  fun `forbid resolvable import to protected branch without protected scope`() {
    expectForbidden { resolvableImport(protectedBranchName) }
  }

  @ProjectApiKeyAuthTestMethod(scopes = [Scope.TRANSLATIONS_EDIT, Scope.KEYS_CREATE, Scope.BRANCH_PROTECTED_MODIFY])
  @Test
  fun `allow resolvable import to protected branch with protected scope`() {
    expectOk { resolvableImport(protectedBranchName) }
  }

  @ProjectApiKeyAuthTestMethod(scopes = [Scope.TRANSLATIONS_EDIT, Scope.KEYS_CREATE])
  @Test
  fun `forbid applying import to protected branch without protected scope`() {
    addImportFiles(protectedBranchName).andIsOk
    expectForbidden { applyImport(protectedBranchName) }
  }

  @ProjectApiKeyAuthTestMethod(scopes = [Scope.TRANSLATIONS_EDIT, Scope.KEYS_CREATE, Scope.BRANCH_PROTECTED_MODIFY])
  @Test
  fun `allow applying import to protected branch with protected scope`() {
    addImportFiles(protectedBranchName).andIsOk
    expectOk { applyImport(protectedBranchName) }
  }

  @ProjectApiKeyAuthTestMethod(scopes = [Scope.TRANSLATIONS_EDIT, Scope.KEYS_CREATE])
  @Test
  fun `forbid applying import by streaming to protected branch without protected scope`() {
    addImportFiles(protectedBranchName).andIsOk
    expectForbidden { performProjectAuthPut("import/apply-streaming?branch=$protectedBranchName") }
  }

  @ProjectApiKeyAuthTestMethod(scopes = [Scope.TRANSLATIONS_EDIT, Scope.KEYS_CREATE, Scope.BRANCH_PROTECTED_MODIFY])
  @Test
  fun `allow applying import by streaming to protected branch with protected scope`() {
    addImportFiles(protectedBranchName).andIsOk
    expectOk { performProjectAuthPut("import/apply-streaming?branch=$protectedBranchName") }
  }

  @ProjectApiKeyAuthTestMethod(scopes = [Scope.TRANSLATIONS_EDIT, Scope.KEYS_CREATE])
  @Test
  fun `forbid importing keys to protected branch without protected scope`() {
    expectForbidden { importKeys(protectedBranchName) }
    expectForbidden { importKeysResolvable(protectedBranchName) }
  }

  @ProjectApiKeyAuthTestMethod(scopes = [Scope.TRANSLATIONS_EDIT, Scope.KEYS_CREATE, Scope.BRANCH_PROTECTED_MODIFY])
  @Test
  fun `allow importing keys to protected branch with protected scope`() {
    expectOk { importKeys(protectedBranchName) }
    expectOk { importKeysResolvable(protectedBranchName) }
  }

  @ProjectApiKeyAuthTestMethod(scopes = [Scope.TRANSLATIONS_EDIT, Scope.KEYS_CREATE])
  @Test
  fun `forbid importing keys to protected branch given per key without protected scope`() {
    expectForbidden { importKeysResolvable(queryBranch = null, itemBranch = protectedBranchName) }
  }

  @ProjectApiKeyAuthTestMethod(scopes = [Scope.TRANSLATIONS_EDIT, Scope.KEYS_CREATE])
  @Test
  fun `forbid importing keys naming another branch when default branch is protected`() {
    protectDefaultBranch()
    expectForbidden { importKeysResolvable(queryBranch = null, itemBranch = testData.unprotectedBranch.name) }
  }

  private fun importKeys(branch: String) =
    performProjectAuthPost(
      "keys/import?branch=$branch",
      mapOf("keys" to listOf(mapOf("name" to "imported-key", "translations" to mapOf("en" to "Imported")))),
    )

  private fun importKeysResolvable(
    queryBranch: String?,
    itemBranch: String? = null,
  ) = performProjectAuthPost(
    "keys/import-resolvable" + queryBranch?.let { "?branch=$it" }.orEmpty(),
    mapOf(
      "keys" to
        listOf(
          mapOf(
            "name" to "resolvable-imported-key",
            "branch" to itemBranch,
            "translations" to mapOf("en" to mapOf("text" to "Imported", "resolution" to "NEW")),
          ),
        ),
    ),
  )

  private val importFile =
    MockMultipartFile(
      "files",
      "en.json",
      MediaType.APPLICATION_JSON_VALUE,
      """{"imported-key": "Imported"}""".toByteArray(),
    )

  private fun singleStepImport(branch: String) =
    performProjectAuthMultipart(
      url = "single-step-import",
      files =
        listOf(
          importFile,
          MockMultipartFile(
            "params",
            "params",
            MediaType.APPLICATION_JSON_VALUE,
            """{"branch": "$branch"}""".toByteArray(),
          ),
        ),
    )

  private fun resolvableImport(branch: String) =
    performProjectAuthPost(
      "single-step-import-resolvable",
      mapOf(
        "branch" to branch,
        "keys" to
          listOf(
            mapOf(
              "name" to "imported-key",
              "translations" to mapOf("en" to mapOf("text" to "Imported", "resolution" to "OVERRIDE")),
            ),
          ),
      ),
    )

  private fun addImportFiles(branch: String) =
    performProjectAuthMultipart(url = "import?branch=$branch", files = listOf(importFile))

  private fun applyImport(branch: String) = performProjectAuthPut("import/apply?branch=$branch")
}
