package io.tolgee.api.v2.controllers.v2ProjectsController

import io.tolgee.ProjectAuthControllerTest
import io.tolgee.development.testDataBuilder.data.ProjectTransferringTestData
import io.tolgee.fixtures.andAssertThatJson
import io.tolgee.fixtures.andIsForbidden
import io.tolgee.fixtures.andIsOk
import io.tolgee.fixtures.andPrettyPrint
import io.tolgee.fixtures.node
import io.tolgee.model.enums.OrganizationRoleType
import io.tolgee.testing.annotations.ProjectJWTAuthTestMethod
import io.tolgee.testing.assert
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc

@SpringBootTest
@AutoConfigureMockMvc
class ProjectsControllerTransferringTest : ProjectAuthControllerTest("/v2/projects/") {
  lateinit var testData: ProjectTransferringTestData

  @AfterEach
  fun cleanup() {
    testDataService.cleanTestData(testData.root)
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `doesn't transfer to organization when not permitted`() {
    testData = ProjectTransferringTestData()
    testDataService.saveTestData(testData.root)
    userAccount = testData.user2
    projectSupplier = { testData.project }
    performProjectAuthPut("/transfer-to-organization/${testData.organization.id}", null).andIsForbidden
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `a maintainer of the target organization can neither transfer into it nor see it as an option`() {
    testData = ProjectTransferringTestData(roleInAnotherOrganization = OrganizationRoleType.MAINTAINER)
    testDataService.saveTestData(testData.root)
    userAccount = testData.user
    projectSupplier = { testData.project }
    performProjectAuthPut("/transfer-to-organization/${testData.anotherOrganization.id}", null).andIsForbidden
    performProjectAuthGet("/transfer-options").andIsOk.andAssertThatJson {
      inPath("$._embedded.transferOptions[*].name").isArray.doesNotContain(testData.anotherOrganization.name)
    }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `a member with the Edit role can neither transfer, change nor delete the project`() {
    testData = ProjectTransferringTestData()
    testDataService.saveTestData(testData.root)
    userAccount = testData.editor
    projectSupplier = { testData.project }
    val organizationOwnedByEditor = testData.anotherOrganization

    performProjectAuthPut("/transfer-to-organization/${organizationOwnedByEditor.id}", null).andIsForbidden
    performProjectAuthGet("/transfer-options").andIsForbidden
    performAuthPut("/v2/projects/${testData.project.id}", mapOf("name" to "Renamed")).andIsForbidden
    performAuthDelete("/v2/projects/${testData.project.id}").andIsForbidden

    val project = projectService.get(testData.project.id)
    project.name.assert.isEqualTo(testData.project.name)
    project.organizationOwner.id.assert
      .isEqualTo(testData.organization.id)
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `provides transfer options`() {
    testData = ProjectTransferringTestData()
    testDataService.saveTestData(testData.root)
    userAccount = testData.user
    projectSupplier = { testData.project }
    performProjectAuthGet("/transfer-options").andPrettyPrint.andIsOk.andAssertThatJson {
      node("_embedded.transferOptions") {
        isArray
        node("[0].name").isEqualTo("Another organization")
      }
    }
  }
}
