package io.tolgee.ee.component.gitIntegration

import io.tolgee.constants.Message
import io.tolgee.testing.assert
import org.assertj.core.api.Assertions.catchThrowableOfType
import org.junit.jupiter.api.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.doThrow
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

class GitProviderRouterTest {
  private val gitHub = mock<GitHubProvider>()
  private val router = GitProviderRouter(gitHub, mock(), null)
  private val repo = GitRepositoryRef(77, "tolgee/app")

  @Test
  fun `a request that fails because the repository is out of reach says so`() {
    failRequestWith(Message.GIT_PROVIDER_REQUEST_FAILED)
    whenever(gitHub.checkAccess(repo)).doThrow(GitProviderException(Message.GIT_PROVIDER_ACCESS_LOST, "Not Found"))

    failureOfRequest().assert.isEqualTo(Message.GIT_PROVIDER_ACCESS_LOST)
  }

  @Test
  fun `a request that fails while the repository can be reached keeps its cause`() {
    failRequestWith(Message.GIT_PROVIDER_REQUEST_FAILED)

    failureOfRequest().assert.isEqualTo(Message.GIT_PROVIDER_REQUEST_FAILED)
  }

  @Test
  fun `a provider that does not answer is not lost access`() {
    failRequestWith(Message.GIT_PROVIDER_REQUEST_FAILED)
    whenever(gitHub.checkAccess(repo)).doThrow(GitProviderException(Message.GIT_PROVIDER_REQUEST_FAILED, "Timeout"))

    failureOfRequest().assert.isEqualTo(Message.GIT_PROVIDER_REQUEST_FAILED)
  }

  @Test
  fun `a failure with a clear cause is not looked into`() {
    failRequestWith(Message.GIT_BRANCH_PROTECTED)

    failureOfRequest().assert.isEqualTo(Message.GIT_BRANCH_PROTECTED)
    verify(gitHub, never()).checkAccess(any())
  }

  private fun failRequestWith(message: Message) {
    whenever(gitHub.compare(repo, "a", "b")).doThrow(GitProviderException(message, null))
  }

  private fun failureOfRequest(): Message {
    return catchThrowableOfType(GitProviderException::class.java) { router.compare(repo, "a", "b") }.messageCode
  }
}
