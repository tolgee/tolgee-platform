package io.tolgee.service.gitIntegration

import io.tolgee.AbstractSpringTest
import io.tolgee.development.testDataBuilder.data.GitIntegrationTestData
import io.tolgee.formats.ExportFormat
import io.tolgee.model.gitIntegration.GitProvider
import io.tolgee.model.gitIntegration.GitPushSchedule
import io.tolgee.repository.gitIntegration.GitAvailableRepositoryRepository
import io.tolgee.repository.gitIntegration.GitBranchMappingRepository
import io.tolgee.repository.gitIntegration.GitRepositoryConnectionRepository
import io.tolgee.service.project.ProjectHardDeletingService
import io.tolgee.testing.assert
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import java.util.Date

@SpringBootTest
class GitRepositoryConnectionPersistenceTest : AbstractSpringTest() {
  @Autowired
  lateinit var connectionRepository: GitRepositoryConnectionRepository

  @Autowired
  lateinit var branchMappingRepository: GitBranchMappingRepository

  @Autowired
  lateinit var availableRepositoryRepository: GitAvailableRepositoryRepository

  @Autowired
  lateinit var projectHardDeletingService: ProjectHardDeletingService

  lateinit var testData: GitIntegrationTestData

  @BeforeEach
  fun setup() {
    testData = GitIntegrationTestData()
    testDataService.saveTestData(testData.root)
  }

  @AfterEach
  fun cleanup() {
    testDataService.cleanTestData(testData.root)
  }

  @Test
  fun `stores a connection with its branch and export settings`() {
    executeInNewTransaction {
      val connection = connectionRepository.findById(testData.connection.self.id).get()
      connection.provider.assert.isEqualTo(GitProvider.GITHUB)
      connection.installationId.assert.isEqualTo(77)
      connection.repositoryId.assert.isEqualTo(testData.availableRepository.self.repositoryId)
      connection.repositoryFullName.assert.isEqualTo("tolgee/app")
      connection.format.assert.isEqualTo(ExportFormat.JSON)
      connection.fileStructureTemplate.assert.isEqualTo("i18n/{languageTag}.json")
      connection.filterBranch.assert.isNull()
      connection.branches.assert.hasSize(1)
      connection.branches
        .single()
        .gitBranch.assert
        .isEqualTo("main")
      connection.branches
        .single()
        .branch.assert
        .isNull()
    }
  }

  @Test
  fun `a connection made without a rhythm pushes only manually`() {
    connectionRepository
      .findById(testData.connection.self.id)
      .get()
      .pushSchedule.assert
      .isEqualTo(GitPushSchedule.MANUAL)
  }

  @Test
  fun `the organization's list holds the available repositories`() {
    val organizationId = testData.project.organizationOwner.id
    availableRepositoryRepository
      .findAllByOrganizationIdAndProvider(organizationId, GitProvider.GITHUB)
      .map { it.fullName }
      .assert
      .containsExactlyInAnyOrder("tolgee/app", "tolgee/web")
  }

  @Test
  fun `hard-deleting the project removes its connections and keeps the organization's list`() {
    val organizationId = testData.project.organizationOwner.id
    executeInNewTransaction {
      projectHardDeletingService.hardDeleteProject(projectService.get(testData.project.id))
    }
    connectionRepository.existsById(testData.connection.self.id).assert.isFalse()
    branchMappingRepository.existsById(testData.branchMapping.self.id).assert.isFalse()
    availableRepositoryRepository
      .findAllByOrganizationIdAndProvider(
        organizationId,
        GitProvider.GITHUB,
      ).assert
      .hasSize(2)
  }

  @Test
  fun `moving the project to another organization removes its connections`() {
    val otherOrganizationId = testData.otherOrganizationUserBuilder.defaultOrganizationBuilder.self.id
    executeInNewTransaction {
      projectService.transferToOrganization(testData.project.id, otherOrganizationId)
    }
    connectionRepository.existsById(testData.connection.self.id).assert.isFalse()
    branchMappingRepository.existsById(testData.branchMapping.self.id).assert.isFalse()
  }

  @Test
  fun `hard-deleting the organization removes its list`() {
    val organizationId = testData.project.organizationOwner.id
    executeInNewTransaction {
      projectHardDeletingService.hardDeleteProject(projectService.get(testData.project.id))
    }
    executeInNewTransaction {
      organizationService.deleteHard(organizationService.get(organizationId))
    }
    availableRepositoryRepository
      .findAllByOrganizationIdAndProvider(
        organizationId,
        GitProvider.GITHUB,
      ).assert
      .isEmpty()
  }
}
