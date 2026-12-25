package io.tolgee.model.branching

import io.tolgee.activity.annotation.ActivityDescribingProp
import io.tolgee.activity.annotation.ActivityLoggedEntity
import io.tolgee.activity.annotation.ActivityLoggedProp
import io.tolgee.activity.annotation.ActivityReturnsExistence
import io.tolgee.model.Project
import io.tolgee.model.StandardAuditModel
import io.tolgee.model.UserAccount
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.FetchType
import jakarta.persistence.Index
import jakarta.persistence.JoinColumn
import jakarta.persistence.ManyToOne
import jakarta.persistence.OneToMany
import jakarta.persistence.OrderBy
import jakarta.persistence.Table
import org.hibernate.annotations.ColumnDefault
import org.hibernate.annotations.SQLRestriction
import java.util.Date

/**
 * Branch entity to support feature branching on keys/translations.
 *
 * Minimal PoC version:
 * - Belongs to a Project.
 * - Has name/slug for identification within a project.
 * - isDefault marks the project's default branch.
 * - isProtected can be used to block mutations.
 * - createdFromBranch references the source branch (optional), useful for merge heuristics.
 *
 * Note: Key.branch relation will be added separately; we intentionally avoid back-references here
 * to keep this change minimal and backward compatible.
 */
@Entity
@Table(
  indexes = [
    Index(columnList = "project_id"),
    Index(columnList = "name"),
  ],
  // unique indexes are created in schema.xml
  // - project_id, name where deleted_at IS NULL
  // - project_id, is_default where is_default is TRUE
)
@ActivityLoggedEntity
@ActivityReturnsExistence
class Branch(
  @ActivityLoggedProp
  @ActivityDescribingProp
  @Column(length = 200)
  var name: String = "",
  @ActivityLoggedProp
  var isDefault: Boolean = false,
  @ActivityLoggedProp
  var isProtected: Boolean = false,
  @Column(name = "pending")
  var pending: Boolean = false,
  @Column(name = "revision", updatable = false)
  @ColumnDefault("0")
  var revision: Int = 0,
  /** The origin's revision when this branch last had all of the origin's changes. */
  @Column(name = "origin_revision", updatable = false)
  var originRevision: Int? = null,
  /** This branch's own revision when the origin last had all of this branch's changes. */
  @Column(name = "merged_revision", updatable = false)
  var mergedRevision: Int? = null,
  // Hibernate 7 cannot filter a fetch-joined collection, so the restriction has to stay here, not in the query.
  @OneToMany(targetEntity = BranchMerge::class, mappedBy = "sourceBranch", fetch = FetchType.LAZY)
  @OrderBy("createdAt DESC")
  @SQLRestriction(
    "id = (select max(m.id) from branch_merge m where m.source_branch_id = source_branch_id " +
      "and m.target_branch_id = (select b.origin_branch_id from branch b where b.id = m.source_branch_id))",
  )
  var merges: MutableList<BranchMerge> = mutableListOf(),
  @OneToMany(targetEntity = BranchMerge::class, mappedBy = "targetBranch", fetch = FetchType.LAZY)
  @SQLRestriction(
    "id = (select max(m.id) from branch_merge m where m.target_branch_id = target_branch_id " +
      "and m.source_branch_id = (select b.origin_branch_id from branch b where b.id = m.target_branch_id))",
  )
  var updates: MutableSet<BranchMerge> = mutableSetOf(),
  var deletedAt: Date? = null,
) : StandardAuditModel() {
  companion object {
    const val DEFAULT_BRANCH_NAME = "main"

    fun createMainBranch(project: Project): Branch {
      val branch =
        Branch(
          name = DEFAULT_BRANCH_NAME,
          isDefault = true,
          isProtected = false,
        )
      branch.project = project
      project.branches.add(branch)
      return branch
    }
  }

  @ManyToOne(optional = false, fetch = FetchType.LAZY)
  @JoinColumn(name = "project_id")
  lateinit var project: Project

  @ManyToOne(fetch = FetchType.LAZY, optional = true)
  @JoinColumn(name = "author_id", nullable = true)
  var author: UserAccount? = null

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "origin_branch_id")
  var originBranch: Branch? = null

  val lastMerge: BranchMerge?
    get() = merges.firstOrNull()

  val lastUpdate: BranchMerge?
    get() = updates.firstOrNull()

  val isActive: Boolean
    get() = deletedAt == null

  val isUpToDateWithOrigin: Boolean
    get() {
      val origin = originBranch ?: return false
      return originRevision == origin.revision
    }

  val isMergedIntoOrigin: Boolean
    get() = originBranch != null && mergedRevision == revision
}
