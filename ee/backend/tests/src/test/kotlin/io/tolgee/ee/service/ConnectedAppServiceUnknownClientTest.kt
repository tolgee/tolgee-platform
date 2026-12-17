package io.tolgee.ee.service

import io.tolgee.AbstractSpringTest
import io.tolgee.development.testDataBuilder.data.ConnectedAppsTestData
import io.tolgee.ee.service.connectedApps.ConnectedAppService
import io.tolgee.repository.oauth2.OAuth2GrantRepository
import io.tolgee.security.oauth2.OAuth2ClientRegistry
import io.tolgee.testing.assert
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.whenever
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.data.domain.Pageable
import org.springframework.test.context.bean.override.mockito.MockitoBean

/** An unknown client is listed by its id, and its grant is still revoked. */
@SpringBootTest
class ConnectedAppServiceUnknownClientTest : AbstractSpringTest() {
  @Autowired
  lateinit var connectedAppService: ConnectedAppService

  @Autowired
  lateinit var grantRepository: OAuth2GrantRepository

  @Autowired
  @MockitoBean
  lateinit var clientRegistry: OAuth2ClientRegistry

  lateinit var testData: ConnectedAppsTestData

  @BeforeEach
  fun setup() {
    testData = ConnectedAppsTestData()
    whenever(clientRegistry.findForExistingGrant(any())).thenReturn(null)
  }

  @AfterEach
  fun cleanup() {
    testDataService.cleanTestData(testData.root)
  }

  @Test
  fun `find lists a grant of a client this server does not know, named by its id`() {
    val grant = testData.addConnectedGrant()
    testDataService.saveTestData(testData.root)

    val page = connectedAppService.find(testData.user.id, Pageable.ofSize(20))

    page.content
      .map { it.clientName }
      .assert
      .containsExactly(grant.clientId)
  }

  @Test
  fun `revokeAllForUser deletes a grant of a client this server does not know`() {
    val grant = testData.addConnectedGrant()
    testDataService.saveTestData(testData.root)

    connectedAppService.disconnectAll(testData.user.id).assert.isEqualTo(1)

    grantRepository.existsById(grant.id).assert.isFalse()
  }
}
