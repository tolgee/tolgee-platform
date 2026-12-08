package io.tolgee.ee.component.gitIntegration

import io.tolgee.ee.component.gitIntegration.GitPullRequestDecision.Closed
import io.tolgee.ee.component.gitIntegration.GitPullRequestDecision.Merged
import io.tolgee.ee.component.gitIntegration.GitPullRequestDecision.Open
import io.tolgee.ee.component.gitIntegration.GitPullRequestDecision.Unknown
import io.tolgee.ee.component.gitIntegration.GitPullRequestStatus.State
import io.tolgee.model.gitIntegration.GitPullRequestState.APPROVED
import io.tolgee.model.gitIntegration.GitPullRequestState.OPEN
import io.tolgee.model.gitIntegration.GitPullRequestState.PAUSED
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import java.util.Date

class GitPullRequestRulesTest {
  private val t0 = 1_800_000_000_000L

  private class Case(
    val name: String,
    val facts: GitPullRequestFacts,
    val status: GitPullRequestStatus,
    val expected: GitPullRequestDecision,
    val parents: Map<String, List<String>> = emptyMap(),
    val comparisons: Map<Pair<String, String>, GitComparison> = emptyMap(),
  )

  private val cases =
    listOf(
      Case("merged", facts(), status(State.MERGED, mergedAt = at(5)), Merged(at(5))),
      Case(
        "merged wins over a foreign tip",
        facts(),
        status(State.MERGED, head = "other", mergedAt = at(5)),
        Merged(at(5)),
      ),
      Case(
        "closed after the last change",
        facts(lastChangeAt = at(0)),
        status(State.CLOSED, closedAt = at(5)),
        Closed(false),
      ),
      Case(
        "closed before the last change",
        facts(lastChangeAt = at(9)),
        status(State.CLOSED, closedAt = at(5)),
        Closed(true),
      ),
      Case(
        "closed, nothing ever changed",
        facts(lastChangeAt = null),
        status(State.CLOSED, closedAt = at(5)),
        Closed(false),
      ),
      Case("the tip is Tolgee's commit", facts(), status(), Open(OPEN, "ours", "target", false)),
      Case(
        "no stored commit takes the tip",
        facts(pushed = null),
        status(head = "any"),
        Open(OPEN, "any", "target", false),
      ),
      Case(
        "the branch was updated from its target",
        facts(),
        status(head = "merge"),
        Open(OPEN, "merge", "target", false),
        parents = mapOf("merge" to listOf("ours", "older-target")),
        comparisons = mapOf(("older-target" to "target") to GitComparison(true, emptyList())),
      ),
      Case(
        "updated from its target and approved",
        facts(),
        status(head = "merge", approved = true),
        Open(APPROVED, "merge", "target", false),
        parents = mapOf("merge" to listOf("ours", "target")),
        comparisons = mapOf(("target" to "target") to GitComparison(true, emptyList())),
      ),
      Case(
        "a merge of something that is not on the target",
        facts(),
        status(head = "merge"),
        Open(PAUSED, "ours", "target", false),
        parents = mapOf("merge" to listOf("ours", "feature")),
        comparisons = mapOf(("feature" to "target") to GitComparison(false, emptyList())),
      ),
      Case(
        "a merge on top of someone else's commit",
        facts(),
        status(head = "merge"),
        Open(PAUSED, "ours", "target", false),
        parents = mapOf("merge" to listOf("theirs", "target")),
      ),
      Case(
        "a commit by a person",
        facts(),
        status(head = "theirs"),
        Open(PAUSED, "ours", "target", false),
        parents = mapOf("theirs" to listOf("ours")),
      ),
      Case(
        "paused wins over approved",
        facts(),
        status(head = "theirs", approved = true),
        Open(PAUSED, "ours", "target", false),
        parents = mapOf("theirs" to listOf("ours")),
      ),
      Case("the branch is gone", facts(), status(head = null), Unknown),
      Case("approved", facts(), status(approved = true), Open(APPROVED, "ours", "target", false)),
      Case(
        "approved keeps the target it was judged against",
        facts(checked = "old"),
        status(approved = true),
        Open(APPROVED, "ours", "old", false),
      ),
      Case(
        "paused keeps the target it was judged against",
        facts(checked = "old"),
        status(head = "theirs"),
        Open(PAUSED, "ours", "old", false),
        parents = mapOf("theirs" to listOf("ours")),
      ),
      Case("no stored target takes the tip", facts(checked = null), status(), Open(OPEN, "ours", "target", false)),
      Case(
        "the target moved, a translation file changed",
        facts(checked = "old"),
        status(),
        Open(OPEN, "ours", "target", true),
        comparisons = mapOf(("old" to "target") to GitComparison(true, listOf("README.md", "i18n/en.json"))),
      ),
      Case(
        "the target moved, nothing in the folder changed",
        facts(checked = "old"),
        status(),
        Open(OPEN, "ours", "target", false),
        comparisons = mapOf(("old" to "target") to GitComparison(true, listOf("README.md", "src/i18n/en.json"))),
      ),
      Case(
        "the target moved, the changed files are not known",
        facts(checked = "old"),
        status(),
        Open(OPEN, "ours", "target", true),
        comparisons = mapOf(("old" to "target") to GitComparison(false, null)),
      ),
    )

  @Test
  fun `decides what a status means`() {
    cases.forEach { case ->
      val decision =
        GitPullRequestRules.decide(
          facts = case.facts,
          status = case.status,
          parentsOf = { sha -> case.parents[sha] ?: error("${case.name}: unexpected parents of $sha") },
          compare = { base, head ->
            case.comparisons[base to head]
              ?: error("${case.name}: unexpected compare $base $head")
          },
        )
      assertThat(decision).describedAs(case.name).isEqualTo(case.expected)
    }
  }

  @Test
  fun `a connection at the root of the repository takes any changed file`() {
    val decision =
      GitPullRequestRules.decide(
        facts = GitPullRequestFacts("ours", "old", null, folder = ""),
        status = status(),
        parentsOf = { error("not expected") },
        compare = { _, _ -> GitComparison(true, listOf("README.md")) },
      )

    assertThat(decision).isEqualTo(Open(OPEN, "ours", "target", true))
  }

  private fun at(minutes: Int) = Date(t0 + minutes * 60_000L)

  private fun facts(
    pushed: String? = "ours",
    checked: String? = "target",
    lastChangeAt: Date? = null,
  ) = GitPullRequestFacts(pushed, checked, lastChangeAt, folder = "i18n/")

  private fun status(
    state: State = State.OPEN,
    head: String? = "ours",
    approved: Boolean = false,
    mergedAt: Date? = null,
    closedAt: Date? = null,
  ) = GitPullRequestStatus(state, mergedAt, closedAt, approved, head, "target")
}
