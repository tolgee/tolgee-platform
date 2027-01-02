package io.tolgee.activity.projectActivity

sealed interface BranchScope {
  val singleBranchId: Long? get() = (this as? Single)?.branchId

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
