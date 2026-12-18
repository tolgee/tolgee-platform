package io.tolgee.ee.unit

import io.tolgee.ee.api.v2.controllers.qa.QaCheckPreviewWebSocketHandler
import io.tolgee.ee.data.qa.QaPreviewWsSessionState
import io.tolgee.ee.service.qa.QaCheckRunnerService
import io.tolgee.model.enums.qa.QaCheckType
import kotlinx.coroutines.Job
import kotlinx.coroutines.runBlocking
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.doAnswer
import org.mockito.kotlin.doThrow
import org.mockito.kotlin.mock
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import org.mockito.kotlin.wheneverBlocking
import org.springframework.web.socket.CloseStatus
import org.springframework.web.socket.TextMessage
import org.springframework.web.socket.WebSocketSession
import tools.jackson.databind.ObjectMapper
import java.io.IOException
import java.util.concurrent.atomic.AtomicBoolean

class QaCheckPreviewWebSocketHandlerTest {
  private val qaCheckRunnerService =
    mock<QaCheckRunnerService> {
      wheneverBlocking { it.runCheckWithDebounce(any(), any()) }.thenReturn(emptyList())
    }

  private val handler =
    QaCheckPreviewWebSocketHandler(
      objectMapper = ObjectMapper(),
      projectQaConfigService = mock(),
      languageService = mock(),
      translationService = mock(),
      qaIssueService = mock(),
      qaCheckRunnerService = qaCheckRunnerService,
      jwtService = mock(),
      adminIpGuard = mock(),
      securityService = mock(),
      projectFeatureGuard = mock(),
      projectService = mock(),
      keyService = mock(),
      glossaryTermService = mock(),
      enabledFeaturesProvider = mock(),
    )

  private val enabledCheckTypes = listOf(QaCheckType.EMPTY_TRANSLATION, QaCheckType.TRIM_CHECK)

  private val state =
    QaPreviewWsSessionState(
      projectId = 1L,
      baseText = null,
      baseLanguageTag = null,
      languageTag = "cs",
      keyId = null,
      translationId = null,
      enabledCheckTypes = enabledCheckTypes,
      isPlural = false,
      baseVariants = null,
      basePluralArgName = null,
      maxCharLimit = null,
      icuPlaceholders = true,
      organizationOwnerId = 1L,
      glossaryEnabled = false,
    )

  private val checksJob = Job().also { state.currentJob = it }

  @Test
  fun `a send failing mid-close stops the run`() {
    assertFailedSendStopsTheRun(IllegalStateException("The remote endpoint was in state [TEXT_PARTIAL_WRITING]"))
  }

  @Test
  fun `a send failing with an IO error stops the run`() {
    assertFailedSendStopsTheRun(IOException("Broken pipe"))
  }

  private fun assertFailedSendStopsTheRun(failure: Exception) {
    val session = sessionWhoseSendsFail(failure)

    runBlocking { handler.runChecks(session, state, "text") }

    verify(session, times(1)).sendMessage(any<TextMessage>())
    verify(session, times(1)).close(CloseStatus.SESSION_NOT_RELIABLE)
    assertThat(checksJob.isCancelled).isTrue()
  }

  private fun sessionWhoseSendsFail(failure: Exception): WebSocketSession {
    val open = AtomicBoolean(true)
    val session = mock<WebSocketSession>()
    whenever(session.isOpen).thenAnswer { open.get() }
    whenever(session.id).thenReturn("s1")
    whenever(session.attributes).thenReturn(mutableMapOf<String, Any>("state" to state))
    doThrow(failure).whenever(session).sendMessage(any<TextMessage>())
    doAnswer { open.set(false) }.whenever(session).close(any())
    return session
  }
}
