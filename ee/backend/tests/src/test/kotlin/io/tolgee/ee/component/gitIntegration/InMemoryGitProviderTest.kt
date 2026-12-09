package io.tolgee.ee.component.gitIntegration

import io.tolgee.constants.Message
import io.tolgee.testing.assert
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.Test
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty

class InMemoryGitProviderTest {
  private val repo = GitRepositoryRef(77, "tolgee/app")

  @Test
  fun `a provider with initial files serves them on a branch nobody created`() {
    val provider = InMemoryGitProvider { mapOf("i18n/en.json" to "{}") }

    val tip = provider.getBranchTip(repo, "main")

    provider.getFile(repo, "i18n/en.json", tip).assert.isEqualTo("{}")
    provider.pushedCommits.assert.isEmpty()
  }

  @Test
  fun `a provider without initial files does not know a branch nobody created`() {
    val provider = InMemoryGitProvider()

    assertThatThrownBy { provider.getBranchTip(repo, "main") }
      .isInstanceOf(GitProviderException::class.java)
      .extracting { (it as GitProviderException).messageCode }
      .isEqualTo(Message.GIT_BRANCH_NOT_FOUND)
  }

  @Test
  fun `the changed paths are unknown when the base is not an ancestor`() {
    val provider = InMemoryGitProvider()
    val first = provider.seedBranch("tolgee/app", "main", mapOf("README.md" to "one", "i18n/en.json" to "{}"))
    val second = provider.seedBranch("tolgee/app", "main", mapOf("README.md" to "two"))

    provider.compare(repo, first.sha, second.sha).assert.isEqualTo(GitComparison(true, listOf("README.md")))
    provider.compare(repo, second.sha, first.sha).assert.isEqualTo(GitComparison(false, null))
  }

  @Test
  fun `the fake provider needs the internal property`() {
    val condition = FakeGitProviderConfiguration::class.java.getAnnotation(ConditionalOnProperty::class.java)

    condition.name
      .toList()
      .assert
      .containsExactly("tolgee.internal.fake-git-provider")
    condition.havingValue.assert.isEqualTo("true")
  }
}
