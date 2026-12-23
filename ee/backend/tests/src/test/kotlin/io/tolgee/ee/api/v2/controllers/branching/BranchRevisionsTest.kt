package io.tolgee.ee.api.v2.controllers.branching

import io.tolgee.ProjectAuthControllerTest
import io.tolgee.constants.Feature
import io.tolgee.development.testDataBuilder.data.BranchRevisionData
import io.tolgee.dtos.request.key.CreateKeyDto
import io.tolgee.dtos.request.key.EditKeyDto
import io.tolgee.ee.component.PublicEnabledFeaturesProvider
import io.tolgee.ee.repository.branching.BranchRepository
import io.tolgee.fixtures.andIsCreated
import io.tolgee.fixtures.generateImage
import io.tolgee.fixtures.waitForNotThrowing
import io.tolgee.model.branching.Branch
import io.tolgee.model.enums.TranslationState
import io.tolgee.testing.annotations.ProjectJWTAuthTestMethod
import io.tolgee.testing.assert
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.data.repository.findByIdOrNull
import org.springframework.mock.web.MockMultipartFile

@SpringBootTest
@AutoConfigureMockMvc
class BranchRevisionsTest : ProjectAuthControllerTest("/v2/projects/") {
  private lateinit var testData: BranchRevisionData

  @Autowired
  private lateinit var branchRepository: BranchRepository

  @Autowired
  private lateinit var enabledFeaturesProvider: PublicEnabledFeaturesProvider

  @BeforeEach
  fun setup() {
    testData = BranchRevisionData()
    testDataService.saveTestData(testData.root)
    userAccount = testData.user
    this.projectSupplier = { testData.project }
    currentDateProvider.forcedDate = currentDateProvider.date
    enabledFeaturesProvider.forceEnabled = setOf(Feature.BRANCHING)
  }

  @AfterEach
  fun cleanup() {
    enabledFeaturesProvider.forceEnabled = null
    currentDateProvider.forcedDate = null
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `editing key increases branch revision`() {
    keyService.edit(testData.firstKey.id, EditKeyDto(name = "first_key", description = "test description"))
    assertBranchMetadataChanged()
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `editing translation text increases branch revision`() {
    translationService.setForKey(
      testData.firstKey,
      mapOf("en" to "new translation text"),
    )
    assertBranchMetadataChanged()
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `changing translation state increases branch revision`() {
    translationService.setStateBatch(testData.translation, TranslationState.REVIEWED)
    assertBranchMetadataChanged()
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `deleting key increases branch revision`() {
    keyService.hardDelete(testData.firstKey.id)
    assertBranchMetadataChanged()
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `soft-deleting key increases branch revision`() {
    keyService.softDeleteMultiple(listOf(testData.firstKey.id))
    assertBranchMetadataChanged()
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `deleting translation increases branch revision`() {
    translationService.deleteByIdIn(listOf(testData.translation.id))
    assertBranchMetadataChanged()
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `adding key increases branch revision`() {
    keyService.create(project, CreateKeyDto(name = "new_key", description = "test description", branch = "dev"))
    assertBranchMetadataChanged()
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `adding key tag increases branch revision`() {
    tagService.tagKey(testData.project.id, testData.firstKey.id, "test")
    assertBranchMetadataChanged()
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `removing key tag increases branch revision`() {
    tagService.removeTag(testData.project.id, testData.firstKey.id, testData.tag.id)
    assertBranchMetadataChanged()
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `comment and screenshot don't increase branch revision`() {
    val revision = testData.devBranch.refresh().revision
    performProjectAuthPost(
      "translations/${testData.translation.id}/comments",
      mapOf("text" to "comment", "state" to "NEEDS_RESOLUTION"),
    ).andIsCreated
    performProjectAuthMultipart(
      url = "keys/${testData.firstKey.id}/screenshots",
      files =
        listOf(
          MockMultipartFile("screenshot", "shot.png", "image/png", generateImage().inputStream.readAllBytes()),
        ),
    ).andIsCreated
    testData.devBranch
      .refresh()
      .revision.assert
      .isEqualTo(revision)
  }

  private fun assertBranchMetadataChanged() {
    waitForNotThrowing(timeout = 3000, pollTime = 500) {
      testData.devBranch
        .refresh()
        .revision.assert
        .isGreaterThan(0)
    }
  }

  private fun Branch.refresh(): Branch = branchRepository.findByIdOrNull(this.id)!!
}
