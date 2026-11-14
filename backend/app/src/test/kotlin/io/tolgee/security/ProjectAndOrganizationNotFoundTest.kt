package io.tolgee.security

import io.tolgee.constants.Caches
import io.tolgee.development.testDataBuilder.data.BaseTestData
import io.tolgee.dtos.request.organization.OrganizationDto
import io.tolgee.fixtures.andIsNotFound
import io.tolgee.fixtures.andIsOk
import io.tolgee.testing.AuthorizedControllerTest
import io.tolgee.testing.ContextRecreatingTest
import io.tolgee.testing.assertions.Assertions.assertThat
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.test.annotation.DirtiesContext

@ContextRecreatingTest
@SpringBootTest(properties = ["tolgee.cache.enabled=true"])
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class ProjectAndOrganizationNotFoundTest : AuthorizedControllerTest() {
  private lateinit var testData: BaseTestData
  private lateinit var otherUserData: BaseTestData

  @BeforeEach
  fun setup() {
    testData = BaseTestData()
    otherUserData = BaseTestData("other_user", "other_project")
    testDataService.saveTestData(testData.root)
    testDataService.saveTestData(otherUserData.root)
    userAccount = testData.user
  }

  @AfterEach
  fun clean() {
    testDataService.cleanTestData(testData.root)
    testDataService.cleanTestData(otherUserData.root)
  }

  @Test
  fun `returns not found for a deleted project`() {
    performAuthGet("/v2/projects/${testData.project.id}/contributors").andIsOk

    projectService.deleteProject(testData.project.id)

    performAuthGet("/v2/projects/${testData.project.id}/contributors").andIsNotFound
  }

  @Test
  fun `returns not found for a deleted organization`() {
    val organizationId = testData.project.organizationOwner.id
    performAuthGet("/v2/organizations/$organizationId/users").andIsOk

    executeInNewTransaction { organizationService.delete(organizationService.get(organizationId)) }

    performAuthGet("/v2/organizations/$organizationId/users").andIsNotFound
  }

  @Test
  fun `an organization is resolvable as soon as it is created`() {
    performAuthGet("/v2/organizations/$LATE_ORGANIZATION").andIsNotFound

    organizationService.create(OrganizationDto(name = LATE_ORGANIZATION, slug = LATE_ORGANIZATION), testData.user)

    performAuthGet("/v2/organizations/$LATE_ORGANIZATION").andIsOk
    userAccount = otherUserData.user
    performAuthGet("/v2/organizations/$LATE_ORGANIZATION").andIsNotFound
  }

  @Test
  fun `returns the same not found response for an inaccessible and a missing organization`() {
    userAccount = otherUserData.user

    val inaccessible = notFoundBody("/v2/organizations/${testData.project.organizationOwner.id}")

    assertThat(inaccessible).contains("organization_not_found")
    assertThat(notFoundBody("/v2/organizations/0")).isEqualTo(inaccessible)
    assertThat(notFoundBody("/v2/organizations/$LATE_ORGANIZATION")).isEqualTo(inaccessible)
  }

  @Test
  fun `caches an organization by id only when it exists`() {
    val organizationId = testData.project.organizationOwner.id
    val cache = cacheManager.getCache(Caches.ORGANIZATIONS)!!

    organizationService.findDto(organizationId)
    organizationService.findDto(0)

    assertThat(cache.get(listOf("id", organizationId))).isNotNull
    assertThat(cache.get(listOf("id", 0L))).isNull()
  }

  private fun notFoundBody(url: String): String {
    val response = performAuthGet(url).andIsNotFound.andReturn().response
    return response.contentAsString
  }

  companion object {
    private const val LATE_ORGANIZATION = "late-organization"
  }
}
