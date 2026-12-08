package io.tolgee.ee.component.gitIntegration

import io.tolgee.constants.Message
import io.tolgee.testing.assert
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.Test
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import java.util.Date

class InMemoryGitProviderTest {
  private val repo = GitRepositoryRef(77, "tolgee/app")

  @Test
  fun `a provider with initial files serves them on a branch nobody created`() {
    val provider = InMemoryGitProvider(mapOf("i18n/en.json" to "{}"))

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
  fun `an approved pull request reads as approved until the approval is dismissed`() {
    val (provider, number) = providerWithPullRequest()

    provider.approve(number)
    provider
      .getPullRequestStatus(repo, number, "tolgee/1/main", "main")
      .approved.assert
      .isTrue()

    provider.dismissApproval(number)
    provider
      .getPullRequestStatus(repo, number, "tolgee/1/main", "main")
      .approved.assert
      .isFalse()
  }

  @Test
  fun `a closed, a reopened and a merged pull request read as such`() {
    val (provider, number) = providerWithPullRequest()
    val closedAt = Date(1_800_000_000_000)
    provider.now = { closedAt }

    provider.close(number)
    val closed = provider.getPullRequestStatus(repo, number, "tolgee/1/main", "main")
    closed.state.assert.isEqualTo(GitPullRequestStatus.State.CLOSED)
    closed.closedAt.assert.isEqualTo(closedAt)
    closed.mergedAt.assert.isNull()

    provider.reopen(number)
    provider.getPullRequestStatus(repo, number, "tolgee/1/main", "main").state.assert.isEqualTo(
      GitPullRequestStatus.State.OPEN,
    )

    provider.merge("tolgee/app", number)
    val merged = provider.getPullRequestStatus(repo, number, "tolgee/1/main", "main")
    merged.state.assert.isEqualTo(GitPullRequestStatus.State.MERGED)
    merged.mergedAt.assert.isEqualTo(closedAt)
  }

  @Test
  fun `a commit by a person moves the head and is not one of Tolgee's`() {
    val (provider, number) = providerWithPullRequest()
    val pushed = provider.pushedCommits.size

    val commit = provider.commitByPerson("tolgee/app", "tolgee/1/main", mapOf("notes.txt" to "hi"))

    provider
      .getPullRequestStatus(repo, number, "tolgee/1/main", "main")
      .headTip.assert
      .isEqualTo(commit.sha)
    provider.pushedCommits.assert.hasSize(pushed)
  }

  @Test
  fun `updating a branch makes a merge commit of the head and the target`() {
    val (provider, number) = providerWithPullRequest()
    val ours = provider.tip("tolgee/app", "tolgee/1/main")!!
    val target = provider.seedBranch("tolgee/app", "main", mapOf("README.md" to "new"))

    val merge = provider.updateBranch("tolgee/app", number)

    provider
      .getCommit(repo, merge.sha)
      .parentShas.assert
      .containsExactly(ours.sha, target.sha)
    merge.files.assert
      .containsEntry("README.md", "new")
      .containsEntry("i18n/en.json", "{\"a\":\"b\"}")
    provider
      .compare(repo, target.sha, merge.sha)
      .baseIsAncestor.assert
      .isTrue()
  }

  @Test
  fun `compare lists the paths that changed and knows an ancestor`() {
    val provider = InMemoryGitProvider()
    val first = provider.seedBranch("tolgee/app", "main", mapOf("README.md" to "one", "i18n/en.json" to "{}"))
    val second = provider.seedBranch("tolgee/app", "main", mapOf("README.md" to "two"))

    val forward = provider.compare(repo, first.sha, second.sha)
    forward.baseIsAncestor.assert.isTrue()
    forward.changedPaths.assert.containsExactly("README.md")
    provider
      .compare(repo, second.sha, first.sha)
      .baseIsAncestor.assert
      .isFalse()
  }

  @Test
  fun `a deleted branch has no tip and deleting it again is fine`() {
    val (provider, number) = providerWithPullRequest()

    provider.deleteBranch(repo, "tolgee/1/main")
    provider.deleteBranch(repo, "tolgee/1/main")

    provider
      .getPullRequestStatus(repo, number, "tolgee/1/main", "main")
      .headTip.assert
      .isNull()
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

  /** A repository with one file on main and an open pull request that changes it. */
  private fun providerWithPullRequest(): Pair<InMemoryGitProvider, Int> {
    val provider = InMemoryGitProvider()
    val base = provider.seedBranch("tolgee/app", "main", mapOf("i18n/en.json" to "{}"))
    val commit = provider.commitFiles(repo, base.sha, mapOf("i18n/en.json" to "{\"a\":\"b\"}"), "update")
    provider.setBranch(repo, "tolgee/1/main", commit)
    val pullRequest = provider.openPullRequest(repo, "tolgee/1/main", "main", "title", "body")
    return provider to pullRequest.number
  }
}
