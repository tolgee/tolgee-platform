package io.tolgee.ee.api.v2.controllers.branching.modifications

import io.tolgee.constants.Feature
import io.tolgee.ee.component.PublicEnabledFeaturesProvider
import io.tolgee.fixtures.BranchModificationTestBase
import io.tolgee.fixtures.andIsBadRequest
import io.tolgee.model.enums.Scope
import io.tolgee.testing.annotations.ProjectApiKeyAuthTestMethod
import io.tolgee.testing.assert
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired

@Suppress("SpringJavaInjectionPointsAutowiringInspection")
class BatchBranchModificationTest : BranchModificationTestBase() {
  @Autowired
  lateinit var enabledFeaturesProvider: PublicEnabledFeaturesProvider

  @BeforeEach
  override fun setup() {
    super.setup()
    enabledFeaturesProvider.forceEnabled = setOf(Feature.BRANCHING, Feature.TRANSLATION_LABELS)
  }

  @ProjectApiKeyAuthTestMethod(
    scopes = [
      Scope.BATCH_PRE_TRANSLATE_BY_TM,
      Scope.BATCH_MACHINE_TRANSLATE,
      Scope.KEYS_DELETE,
      Scope.KEYS_EDIT,
      Scope.TRANSLATIONS_EDIT,
      Scope.TRANSLATIONS_STATE_EDIT,
      Scope.TRANSLATION_LABEL_ASSIGN,
    ],
  )
  @Test
  fun `forbid starting batch jobs on protected branch without protected scope`() {
    startJobResponseStatuses(listOf(testData.protectedKey.id)).filterValues { it != 403 }.assert.isEmpty()
  }

  @ProjectApiKeyAuthTestMethod(
    scopes = [
      Scope.BATCH_PRE_TRANSLATE_BY_TM,
      Scope.BATCH_MACHINE_TRANSLATE,
      Scope.KEYS_DELETE,
      Scope.KEYS_EDIT,
      Scope.TRANSLATIONS_EDIT,
      Scope.TRANSLATIONS_STATE_EDIT,
      Scope.TRANSLATION_LABEL_ASSIGN,
      Scope.BRANCH_PROTECTED_MODIFY,
    ],
  )
  @Test
  fun `allow starting batch jobs on protected branch with protected scope`() {
    startJobResponseStatuses(listOf(testData.protectedKey.id)).filterValues { it != 200 }.assert.isEmpty()
  }

  @ProjectApiKeyAuthTestMethod(scopes = [Scope.KEYS_EDIT])
  @Test
  fun `forbid batch job when any of the keys is on protected branch`() {
    val unprotected = testData.branchedKey.id
    val protected = testData.protectedKey.id
    expectForbidden { startJob("tag-keys", tagKeysBody(listOf(unprotected, protected))) }
    expectForbidden { startJob("tag-keys", tagKeysBody(listOf(protected, unprotected))) }
  }

  @ProjectApiKeyAuthTestMethod(scopes = [Scope.KEYS_EDIT])
  @Test
  fun `forbid batch job on key without branch when default branch is protected`() {
    protectDefaultBranch()
    detachFromBranch(testData.branchedKey)
    expectForbidden { startJob("tag-keys", tagKeysBody(listOf(testData.branchedKey.id))) }
  }

  @ProjectApiKeyAuthTestMethod(scopes = [Scope.KEYS_EDIT])
  @Test
  fun `allow tagging keys by batch job on non-protected branch`() {
    expectOk { startJob("tag-keys", tagKeysBody(listOf(testData.branchedKey.id))) }
  }

  @ProjectApiKeyAuthTestMethod(scopes = [Scope.KEYS_EDIT])
  @Test
  fun `forbid batch job on non-default branch when branching feature is disabled`() {
    enabledFeaturesProvider.forceEnabled = emptySet()
    startJob("tag-keys", tagKeysBody(listOf(testData.protectedKey.id))).andIsBadRequest
  }

  @ProjectApiKeyAuthTestMethod(scopes = [Scope.KEYS_CREATE, Scope.KEYS_DELETE])
  @Test
  fun `forbid starting trash batch jobs on protected branch without protected scope`() {
    trashProtectedKey()
    expectForbidden { startJob("restore-keys", keyIds(listOf(testData.protectedKey.id))) }
    expectForbidden { startJob("hard-delete-keys", keyIds(listOf(testData.protectedKey.id))) }
  }

  @ProjectApiKeyAuthTestMethod(scopes = [Scope.KEYS_CREATE, Scope.BRANCH_PROTECTED_MODIFY])
  @Test
  fun `allow restoring keys by batch job on protected branch with protected scope`() {
    trashProtectedKey()
    expectOk { startJob("restore-keys", keyIds(listOf(testData.protectedKey.id))) }
  }

  @ProjectApiKeyAuthTestMethod(scopes = [Scope.KEYS_DELETE, Scope.BRANCH_PROTECTED_MODIFY])
  @Test
  fun `allow hard deleting keys by batch job on protected branch with protected scope`() {
    trashProtectedKey()
    expectOk { startJob("hard-delete-keys", keyIds(listOf(testData.protectedKey.id))) }
  }

  private fun startJobResponseStatuses(keyIds: List<Long>): Map<String, Int> {
    val keys = keyIds(keyIds)
    val languages = keys + ("languageIds" to listOf(testData.de.id))
    val targetLanguages = keys + ("targetLanguageIds" to listOf(testData.de.id))
    val labels = languages + ("labelIds" to listOf(testData.thirdLabel.id))
    return mapOf(
      "pre-translate-by-tm" to targetLanguages,
      "machine-translate" to targetLanguages,
      "set-translation-state" to languages + ("state" to "REVIEWED"),
      "clear-translations" to languages,
      "copy-translations" to targetLanguages + ("sourceLanguageId" to testData.en.id),
      "tag-keys" to tagKeysBody(keyIds),
      "untag-keys" to tagKeysBody(keyIds),
      "set-keys-namespace" to keys + ("namespace" to "batch-namespace"),
      "assign-translation-label" to labels,
      "unassign-translation-label" to labels,
      "delete-keys" to keys,
    ).mapValues { (job, body) -> startJob(job, body).andReturn().response.status }
  }

  private fun tagKeysBody(keyIds: List<Long>) = keyIds(keyIds) + ("tags" to listOf("batch-tag"))

  private fun keyIds(keyIds: List<Long>) = mapOf<String, Any>("keyIds" to keyIds)

  private fun startJob(
    job: String,
    body: Map<String, Any>,
  ) = performProjectAuthPost("start-batch-job/$job", body)
}
