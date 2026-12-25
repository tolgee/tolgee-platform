package io.tolgee.ee.component.gitIntegration

import io.tolgee.ee.component.gitIntegration.GitPullRequestDecision.Closed
import io.tolgee.ee.component.gitIntegration.GitPullRequestDecision.HeadBranchGone
import io.tolgee.ee.component.gitIntegration.GitPullRequestDecision.Merged
import io.tolgee.ee.component.gitIntegration.GitPullRequestDecision.Open
import io.tolgee.ee.component.gitIntegration.GitPullRequestStatus.State
import io.tolgee.model.gitIntegration.GitPullRequestState.APPROVED
import io.tolgee.model.gitIntegration.GitPullRequestState.OPEN
import io.tolgee.model.gitIntegration.GitPullRequestState.PAUSED
import io.tolgee.testing.assert
import org.junit.jupiter.api.Test
import java.util.Date

class GitPullRequestRulesTest {
  private val parents = mutableMapOf<String, List<String>>()
  private val comparisons = mutableMapOf<Pair<String, String>, GitComparison>()
  private val endedAt = Date(1_800_000_000_000L)

  @Test
  fun `a merged pull request is merged`() {
    decide(state = State.MERGED, mergedAt = endedAt).assert.isEqualTo(Merged(endedAt))
  }

  @Test
  fun `merged wins over a foreign tip`() {
    decide(state = State.MERGED, head = "other", mergedAt = endedAt).assert.isEqualTo(Merged(endedAt))
  }

  @Test
  fun `a closed pull request is closed`() {
    decide(state = State.CLOSED, closedAt = endedAt).assert.isEqualTo(Closed(endedAt))
  }

  @Test
  fun `closed wins over a foreign tip`() {
    decide(state = State.CLOSED, head = "other", closedAt = endedAt).assert.isEqualTo(Closed(endedAt))
  }

  @Test
  fun `the tip is Tolgee's commit`() {
    decide().assert.isEqualTo(Open(OPEN, "ours", "target", false))
  }

  @Test
  fun `nothing stored, the tip is one commit on the target tip`() {
    commit("any", on = "target")

    decide(pushed = null, head = "any").assert.isEqualTo(Open(OPEN, "any", "target", false))
  }

  @Test
  fun `nothing stored, the tip is one commit on an older target commit`() {
    commit("any", on = "older-target")
    compared("older-target", ancestor = true)

    decide(pushed = null, head = "any").assert.isEqualTo(Open(OPEN, "any", "target", false))
  }

  @Test
  fun `nothing stored, translation files changed on the target since the tip was built`() {
    commit("any", on = "older-target")
    compared("older-target", ancestor = true, changed = listOf("i18n/en.json"))

    decide(pushed = null, checked = null, head = "any").assert.isEqualTo(Open(OPEN, "any", "older-target", true))
  }

  @Test
  fun `nothing stored, the tip sits on a commit that is not on the target`() {
    commit("theirs", on = "tolgees")
    compared("tolgees", ancestor = false, changed = null)

    decide(pushed = null, head = "theirs").assert.isEqualTo(Open(PAUSED, null, "target", false))
  }

  @Test
  fun `nothing stored, the tip is a merge commit`() {
    merge("merge", "tolgees", "target")

    decide(pushed = null, head = "merge").assert.isEqualTo(Open(PAUSED, null, "target", false))
  }

  @Test
  fun `the branch was updated from its target`() {
    ownMerge("merge", "older-target")
    compared("older-target", ancestor = true)

    decide(head = "merge").assert.isEqualTo(Open(OPEN, "merge", "target", false))
  }

  @Test
  fun `updated from its target and approved`() {
    ownMerge("merge", "target")

    decide(head = "merge", approved = true).assert.isEqualTo(Open(APPROVED, "merge", "target", false))
  }

  @Test
  fun `updated from its target after translation files changed there`() {
    ownMerge("merge", "target")

    decide(checked = "old", head = "merge").assert.isEqualTo(Open(OPEN, "merge", "target", false))
  }

  @Test
  fun `a merge of something that is not on the target`() {
    merge("merge", "ours", "feature")
    compared("feature", ancestor = false)

    decide(head = "merge").assert.isEqualTo(Open(PAUSED, "ours", "target", false))
  }

  @Test
  fun `a merge that brings a file Tolgee's commit did not change`() {
    ownMerge("merge", "target", brought = listOf("i18n/en.json", "src/app.ts"))

    decide(head = "merge").assert.isEqualTo(Open(PAUSED, "ours", "target", false))
  }

  @Test
  fun `a merge on top of someone else's commit`() {
    merge("merge", "theirs", "target")

    decide(head = "merge").assert.isEqualTo(Open(PAUSED, "ours", "target", false))
  }

  @Test
  fun `a commit by a person`() {
    commit("theirs", on = "ours")

    decide(head = "theirs").assert.isEqualTo(Open(PAUSED, "ours", "target", false))
  }

  @Test
  fun `paused wins over approved`() {
    commit("theirs", on = "ours")

    decide(head = "theirs", approved = true).assert.isEqualTo(Open(PAUSED, "ours", "target", false))
  }

  @Test
  fun `the branch is gone`() {
    decide(head = null).assert.isEqualTo(HeadBranchGone)
  }

  @Test
  fun `approved`() {
    decide(approved = true).assert.isEqualTo(Open(APPROVED, "ours", "target", false))
  }

  @Test
  fun `approved keeps the target it was judged against`() {
    decide(checked = "old", approved = true).assert.isEqualTo(Open(APPROVED, "ours", "old", false))
  }

  @Test
  fun `paused keeps the target it was judged against`() {
    commit("theirs", on = "ours")

    decide(checked = "old", head = "theirs").assert.isEqualTo(Open(PAUSED, "ours", "old", false))
  }

  @Test
  fun `no stored target takes the tip`() {
    decide(checked = null).assert.isEqualTo(Open(OPEN, "ours", "target", false))
  }

  @Test
  fun `the target moved, a translation file changed`() {
    compared("old", ancestor = true, changed = listOf("README.md", "i18n/en.json"))

    decide(checked = "old").assert.isEqualTo(Open(OPEN, "ours", "old", true))
  }

  @Test
  fun `the target moved, nothing in the folder changed`() {
    compared("old", ancestor = true, changed = listOf("README.md", "src/i18n/en.json"))

    decide(checked = "old").assert.isEqualTo(Open(OPEN, "ours", "target", false))
  }

  @Test
  fun `the target moved, the changed files are not known`() {
    compared("old", ancestor = true, changed = null)

    decide(checked = "old").assert.isEqualTo(Open(OPEN, "ours", "old", true))
  }

  @Test
  fun `the target was rewritten`() {
    compared("old", ancestor = false)

    decide(checked = "old").assert.isEqualTo(Open(OPEN, "ours", "old", true))
  }

  @Test
  fun `a waiting push is left to judge the moved target`() {
    decide(checked = "old", pushWaits = true).assert.isEqualTo(Open(OPEN, "ours", "old", false))
  }

  @Test
  fun `a connection at the root of the repository takes any changed file`() {
    compared("old", ancestor = true, changed = listOf("README.md"))

    decide(checked = "old", folder = "").assert.isEqualTo(Open(OPEN, "ours", "old", true))
  }

  /** The pull request's branch points at "ours" and the target branch at "target" unless said otherwise. */
  private fun decide(
    pushed: String? = "ours",
    checked: String? = "target",
    pushWaits: Boolean = false,
    folder: String = "i18n/",
    state: State = State.OPEN,
    head: String? = "ours",
    approved: Boolean = false,
    mergedAt: Date? = null,
    closedAt: Date? = null,
  ): GitPullRequestDecision {
    return GitPullRequestRules.decide(
      facts = GitPullRequestFacts(pushed, checked, folder, pushWaits),
      status = GitPullRequestStatus(state, mergedAt, closedAt, approved, head, "target"),
      parentsOf = { sha -> parents[sha] ?: error("unexpected parents of $sha") },
      compare = { base, tip -> comparisons[base to tip] ?: error("unexpected compare $base $tip") },
    )
  }

  private fun commit(
    sha: String,
    on: String,
  ) {
    parents[sha] = listOf(on)
  }

  private fun merge(
    sha: String,
    first: String,
    second: String,
  ) {
    parents[sha] = listOf(first, second)
  }

  /** A merge of [target] into Tolgee's commit "ours", which changed i18n/en.json on "base". */
  private fun ownMerge(
    sha: String,
    target: String,
    brought: List<String> = listOf("i18n/en.json"),
  ) {
    merge(sha, "ours", target)
    commit("ours", on = "base")
    comparisons["base" to "ours"] = GitComparison(true, listOf("i18n/en.json"))
    comparisons[target to sha] = GitComparison(true, brought)
  }

  /** What the provider answers when [base] is compared with the tip of the target branch. */
  private fun compared(
    base: String,
    ancestor: Boolean,
    changed: List<String>? = emptyList(),
  ) {
    comparisons[base to "target"] = GitComparison(ancestor, changed)
  }
}
