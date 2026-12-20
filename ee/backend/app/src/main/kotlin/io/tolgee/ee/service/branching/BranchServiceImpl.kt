package io.tolgee.ee.service.branching

import io.tolgee.Metrics
import io.tolgee.activity.ActivityHolder
import io.tolgee.activity.data.ActivityType
import io.tolgee.activity.data.RevisionType
import io.tolgee.constants.Message
import io.tolgee.dtos.queryResults.branching.BranchMergeChangeView
import io.tolgee.dtos.queryResults.branching.BranchMergeConflictView
import io.tolgee.dtos.queryResults.branching.BranchMergeView
import io.tolgee.dtos.request.branching.DryRunMergeBranchRequest
import io.tolgee.dtos.request.branching.ResolveAllBranchMergeConflictsRequest
import io.tolgee.dtos.request.branching.ResolveBranchMergeConflictRequest
import io.tolgee.dtos.request.branching.SetBranchMergeChangesExcludedRequest
import io.tolgee.ee.repository.branching.BranchRepository
import io.tolgee.ee.repository.branching.KeySnapshotRepository
import io.tolgee.ee.service.TaskService
import io.tolgee.events.OnBranchCreated
import io.tolgee.events.OnBranchSoftDeleted
import io.tolgee.exceptions.BadRequestException
import io.tolgee.exceptions.NotFoundException
import io.tolgee.exceptions.PermissionException
import io.tolgee.model.Project
import io.tolgee.model.UserAccount
import io.tolgee.model.branching.Branch
import io.tolgee.model.branching.BranchMerge
import io.tolgee.model.branching.BranchMergeFilters
import io.tolgee.model.enums.BranchKeyMergeChangeType
import io.tolgee.repository.branching.KeyMetaSnapshotRepository
import io.tolgee.repository.branching.TranslationSnapshotRepository
import io.tolgee.repository.contentDelivery.ContentDeliveryConfigRepository
import io.tolgee.security.authentication.AuthenticationFacade
import io.tolgee.service.branching.AbstractBranchService
import io.tolgee.service.branching.BranchCopyService
import jakarta.persistence.EntityManager
import org.springframework.context.ApplicationEventPublisher
import org.springframework.context.annotation.Primary
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.util.Date

@Primary
@Service
class BranchServiceImpl(
  override val branchRepository: BranchRepository,
  override val branchMergeService: BranchMergeService,
  private val entityManager: EntityManager,
  override val contentDeliveryConfigRepository: ContentDeliveryConfigRepository,
  override val keySnapshotRepository: KeySnapshotRepository,
  override val translationSnapshotRepository: TranslationSnapshotRepository,
  override val keyMetaSnapshotRepository: KeyMetaSnapshotRepository,
  private val branchCopyService: BranchCopyService,
  private val branchSnapshotService: BranchSnapshotService,
  private val taskService: TaskService,
  private val authenticationFacade: AuthenticationFacade,
  private val projectBranchingMigrationService: ProjectBranchingMigrationService,
  private val activityHolder: ActivityHolder,
  private val applicationEventPublisher: ApplicationEventPublisher,
  private val metrics: Metrics,
) : AbstractBranchService(
    branchRepository,
    branchMergeService,
    contentDeliveryConfigRepository,
    keySnapshotRepository,
    translationSnapshotRepository,
    keyMetaSnapshotRepository,
  ) {
  override fun getBranches(
    projectId: Long,
    page: Pageable,
    search: String?,
    literalSearch: Boolean,
  ): Page<Branch> {
    return branchRepository.getAllProjectBranches(projectId, page, search, literalSearch)
  }

  private fun getActiveBranch(
    projectId: Long,
    branchId: Long,
  ): Branch {
    return branchRepository.findActiveByProjectIdAndId(projectId, branchId)
      ?: throw NotFoundException(Message.BRANCH_NOT_FOUND)
  }

  private fun getActiveBranchWithMerge(
    projectId: Long,
    branchId: Long,
  ) = branchRepository.findActiveWithLatestMerge(projectId, branchId)
    ?: throw NotFoundException(Message.BRANCH_NOT_FOUND)

  @Transactional
  override fun renameBranch(
    projectId: Long,
    branchId: Long,
    name: String,
  ): Branch {
    val branch = getActiveBranchWithMerge(projectId, branchId)
    branchRepository.findActiveByProjectIdAndName(projectId, name)?.let {
      if (it.id != branchId) {
        throw BadRequestException(Message.BRANCH_ALREADY_EXISTS)
      }
    }
    branch.name = name
    branchRepository.save(branch)
    return branch
  }

  @Transactional
  override fun setProtected(
    projectId: Long,
    branchId: Long,
    isProtected: Boolean,
  ): Branch {
    val branch = getActiveBranchWithMerge(projectId, branchId)
    branch.isProtected = isProtected
    branchRepository.save(branch)
    // Who may apply them was checked before the branch became protected.
    if (isProtected) branchMergeService.markOpenMergesIntoOutdated(branch)
    return branch
  }

  private fun getBranch(
    projectId: Long,
    branchId: Long,
  ): Branch {
    return branchRepository.findByProjectIdAndId(projectId, branchId)
      ?: throw NotFoundException(Message.BRANCH_NOT_FOUND)
  }

  @Transactional
  override fun createBranch(
    projectId: Long,
    name: String,
    originBranchId: Long,
    author: UserAccount,
    isProtected: Boolean,
  ): Branch {
    return metrics.branchCreateTimer.recordCallable {
      val originBranch =
        branchRepository.findActiveByProjectIdAndId(projectId, originBranchId) ?: throw NotFoundException(
          Message.ORIGIN_BRANCH_NOT_FOUND,
        )

      val branch =
        createBranch(projectId, name, author).also {
          it.originBranch = originBranch
          it.originRevision = originBranch.revision
          it.mergedRevision = it.revision
          it.isProtected = isProtected
        }
      branchRepository.save(branch)

      branchCopyService.copy(projectId, originBranch, branch)
      branchSnapshotService.createInitialSnapshot(projectId, originBranch, branch)
      applicationEventPublisher.publishEvent(OnBranchCreated(projectId, branch.id))

      branch
    }!!
  }

  private fun createBranch(
    projectId: Long,
    name: String,
    author: UserAccount,
  ): Branch {
    branchRepository.findActiveByProjectIdAndName(projectId, name)?.let {
      throw BadRequestException(Message.BRANCH_ALREADY_EXISTS)
    }
    val project = entityManager.getReference(Project::class.java, projectId)

    return Branch().apply {
      this.project = project
      this.name = name
      this.author = author
    }
  }

  @Transactional
  override fun deleteBranch(
    projectId: Long,
    branchId: Long,
  ) {
    metrics.branchDeleteTimer.record(
      Runnable {
        val branch = getBranch(projectId, branchId)
        if (branch.isDefault) throw PermissionException(Message.CANNOT_DELETE_DEFAULT_BRANCH)
        if (branchRepository.existsActiveByOriginBranchId(branchId)) {
          throw BadRequestException(Message.CANNOT_DELETE_BRANCH_WITH_CHILDREN)
        }
        activityHolder.forceEntityRevisionType(branch, RevisionType.DEL)
        branch.deletedAt = Date()
        branchRepository.save(branch)
        applicationEventPublisher.publishEvent(OnBranchSoftDeleted(projectId, branchId))
      },
    )
  }

  @Transactional
  override fun dryRunMerge(
    projectId: Long,
    request: DryRunMergeBranchRequest,
  ): BranchMerge {
    val sourceBranch = getActiveBranch(projectId, request.sourceBranchId)
    return dryRunMerge(
      sourceBranch,
      resolveMergeTarget(projectId, sourceBranch, request.targetBranchId),
      request.filters.withoutBlankTags(),
    )
  }

  @Transactional
  fun dryRunMerge(
    sourceBranch: Branch,
    targetBranch: Branch,
    filters: BranchMergeFilters = BranchMergeFilters(),
  ): BranchMerge {
    return branchMergeService.dryRun(sourceBranch, targetBranch, filters)
  }

  private fun resolveMergeTarget(
    projectId: Long,
    source: Branch,
    targetBranchId: Long?,
  ): Branch {
    if (targetBranchId == null) {
      val origin = source.originBranch ?: throw BadRequestException(Message.ORIGIN_BRANCH_NOT_FOUND)
      return getActiveBranch(projectId, origin.id)
    }
    val target = getActiveBranch(projectId, targetBranchId)
    if (source.originBranch?.id == target.id || target.originBranch?.id == source.id) {
      return target
    }
    throw BadRequestException(Message.BRANCH_MERGE_BRANCHES_NOT_RELATED)
  }

  @Transactional
  override fun applyMerge(
    projectId: Long,
    mergeId: Long,
    deleteBranch: Boolean?,
    previewVersion: Long?,
  ) {
    val merge = branchMergeService.getActiveMergeForUpdate(projectId, mergeId)
    branchMergeService.lockBranches(merge)
    if (!merge.sourceBranch.isActive || !merge.targetBranch.isActive) {
      throw NotFoundException(Message.BRANCH_NOT_FOUND)
    }
    if (previewVersion != null && previewVersion != merge.previewVersion) {
      throw BadRequestException(Message.BRANCH_MERGE_REVISION_NOT_VALID)
    }
    if (merge.isUpdate) activityHolder.activity = ActivityType.BRANCH_UPDATE
    if (!merge.isReadyToMerge) {
      if (!merge.isRevisionValid) {
        throw BadRequestException(Message.BRANCH_MERGE_REVISION_NOT_VALID)
      }
      if (!merge.isResolved) {
        throw BadRequestException(Message.BRANCH_MERGE_CONFLICTS_NOT_RESOLVED)
      }
    }
    val view = branchMergeService.getMergeView(projectId, mergeId)
    val shouldDelete = (deleteBranch ?: !view.isSelective) && view.canDeleteSourceBranch
    branchMergeService.applyMerge(merge, keepsSourceBranch = !shouldDelete)
    if (!shouldDelete) {
      return
    }
    taskService.moveTasksAfterMerge(projectId, merge.sourceBranch, merge.targetBranch)
    deleteBranch(projectId, merge.sourceBranch.id)
  }

  override fun getBranchMergeView(
    projectId: Long,
    mergeId: Long,
  ): BranchMergeView {
    return branchMergeService.getMergeView(projectId, mergeId)
  }

  @Transactional
  override fun refreshMerge(
    projectId: Long,
    mergeId: Long,
    filters: BranchMergeFilters?,
  ): BranchMergeView {
    val merge = branchMergeService.getActiveMergeForUpdate(projectId, mergeId)
    branchMergeService.refresh(merge, filters?.withoutBlankTags())
    return branchMergeService.getMergeView(projectId, mergeId)
  }

  override fun getBranchMerges(
    projectId: Long,
    pageable: Pageable,
  ): Page<BranchMergeView> {
    return branchMergeService.getMerges(projectId, pageable)
  }

  @Transactional
  override fun getBranchMergeConflicts(
    projectId: Long,
    branchMergeId: Long,
    pageable: Pageable,
  ): Page<BranchMergeConflictView> {
    val project = entityManager.getReference(Project::class.java, projectId)
    val user = authenticationFacade.authenticatedUser
    return branchMergeService.getConflicts(project, branchMergeId, pageable, user.id)
  }

  @Transactional
  override fun getBranchMergeChanges(
    projectId: Long,
    branchMergeId: Long,
    type: BranchKeyMergeChangeType?,
    pageable: Pageable,
  ): Page<BranchMergeChangeView> {
    val project = entityManager.getReference(Project::class.java, projectId)
    val user = authenticationFacade.authenticatedUser
    return branchMergeService.getChanges(project, branchMergeId, type, pageable, user.id)
  }

  @Transactional
  override fun getBranchMergeChange(
    projectId: Long,
    branchMergeId: Long,
    changeId: Long,
  ): BranchMergeChangeView {
    val project = entityManager.getReference(Project::class.java, projectId)
    val user = authenticationFacade.authenticatedUser
    return branchMergeService.getChange(project, branchMergeId, changeId, user.id)
  }

  @Transactional
  override fun resolveConflict(
    projectId: Long,
    mergeId: Long,
    request: ResolveBranchMergeConflictRequest,
  ) {
    branchMergeService.resolveConflict(projectId, mergeId, request.changeId, request.resolve)
  }

  @Transactional
  override fun resolveAllConflicts(
    projectId: Long,
    mergeId: Long,
    request: ResolveAllBranchMergeConflictsRequest,
  ) {
    branchMergeService.resolveAllConflicts(projectId, mergeId, request.resolve)
  }

  @Transactional
  override fun setChangesExcluded(
    projectId: Long,
    mergeId: Long,
    request: SetBranchMergeChangesExcludedRequest,
  ) {
    branchMergeService.setChangesExcluded(projectId, mergeId, request)
  }

  @Transactional
  override fun deleteMerge(
    projectId: Long,
    mergeId: Long,
  ) {
    branchMergeService.deleteMerge(projectId, mergeId)
  }

  override fun enableBranchingOnProject(projectId: Long) {
    projectBranchingMigrationService.enableBranching(projectId)
  }
}
