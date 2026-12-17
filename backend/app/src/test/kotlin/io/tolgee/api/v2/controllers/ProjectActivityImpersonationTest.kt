package io.tolgee.api.v2.controllers

import io.tolgee.ActivityTestUtil
import io.tolgee.development.testDataBuilder.data.BaseTestData
import io.tolgee.fixtures.andAssertThatJson
import io.tolgee.fixtures.andIsCreated
import io.tolgee.fixtures.andIsOk
import io.tolgee.model.UserAccount
import io.tolgee.model.enums.UserSessionType
import io.tolgee.testing.AuthorizedControllerTest
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.http.HttpHeaders

@SpringBootTest
@AutoConfigureMockMvc
class ProjectActivityImpersonationTest : AuthorizedControllerTest() {
  @Autowired
  private lateinit var activityUtil: ActivityTestUtil

  lateinit var testData: BaseTestData
  lateinit var admin: UserAccount

  @BeforeEach
  fun setup() {
    testData = BaseTestData()
    admin =
      testData.root
        .addUserAccount {
          username = "activity_impersonating_admin"
          name = "Impersonating Admin"
          role = UserAccount.Role.ADMIN
        }.self
    testDataService.saveTestData(testData.root)
  }

  @AfterEach
  fun cleanup() {
    testDataService.cleanTestData(testData.root)
  }

  @Test
  fun `returns the impersonating admin only for activity made while impersonating`() {
    val userToken = jwtService.emitToken(testData.user.id, type = UserSessionType.TEST)
    val impersonationToken =
      jwtService.emitToken(
        userAccountId = testData.user.id,
        type = UserSessionType.IMPERSONATION,
        actingAsUserAccountId = admin.id,
        isSuper = true,
      )

    createKey("normal_key", userToken)
    val normalRevisionId = activityUtil.getLastRevision()!!.id
    createKey("impersonated_key", impersonationToken)
    val impersonatedRevisionId = activityUtil.getLastRevision()!!.id

    getRevision(impersonatedRevisionId, userToken).andAssertThatJson {
      node("author.id").isEqualTo(testData.user.id)
      node("impersonatedBy.id").isEqualTo(admin.id)
      node("impersonatedBy.name").isEqualTo("Impersonating Admin")
    }
    getRevision(normalRevisionId, userToken).andAssertThatJson {
      node("author.id").isEqualTo(testData.user.id)
      node("impersonatedBy").isNull()
    }
  }

  private fun createKey(
    name: String,
    token: String,
  ) = performPost("/v2/projects/${testData.project.id}/keys", mapOf("name" to name), bearer(token)).andIsCreated

  private fun getRevision(
    revisionId: Long,
    token: String,
  ) = performGet("/v2/projects/${testData.project.id}/activity/revisions/$revisionId", bearer(token)).andIsOk

  private fun bearer(token: String) = HttpHeaders().apply { add("Authorization", "Bearer $token") }
}
