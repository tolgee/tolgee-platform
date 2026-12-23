package io.tolgee.activity.projectActivity

/** Which branches' modified entities an activity view contains. */
sealed interface BranchScope {
  data object Default : BranchScope

  data object AllActive : BranchScope

  data class Single(
    val branchId: Long,
  ) : BranchScope

  companion object {
    fun singleOrDefault(branchId: Long?): BranchScope {
      branchId ?: return Default
      return Single(branchId)
    }
  }
}
