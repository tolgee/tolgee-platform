package io.tolgee.mcp.tools

import io.tolgee.api.v2.controllers.branching.BranchesFacade
import io.tolgee.constants.Message
import io.tolgee.dtos.queryResults.branching.BranchMergeChangeView
import io.tolgee.dtos.queryResults.branching.BranchMergeView
import io.tolgee.dtos.request.branching.ApplyBranchMergeRequest
import io.tolgee.dtos.request.branching.DryRunMergeBranchRequest
import io.tolgee.dtos.request.branching.ResolveAllBranchMergeConflictsRequest
import io.tolgee.dtos.request.branching.ResolveBranchMergeConflictRequest
import io.tolgee.exceptions.BadRequestException
import io.tolgee.exceptions.NotFoundException
import io.tolgee.mcp.McpRequestContext
import io.tolgee.mcp.McpToolsProvider
import io.tolgee.mcp.buildSpec
import io.tolgee.model.branching.Branch
import io.tolgee.model.enums.BranchKeyMergeChangeType
import io.tolgee.model.enums.BranchKeyMergeResolutionType
import io.tolgee.model.key.Key
import io.tolgee.util.executeInNewTransaction
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass
import org.springframework.data.domain.PageRequest
import org.springframework.data.domain.Pageable
import org.springframework.data.domain.Sort
import org.springframework.stereotype.Component
import org.springframework.transaction.PlatformTransactionManager

@Component
@ConditionalOnClass(name = ["io.tolgee.ee.service.branching.BranchServiceImpl"])
class BranchMcpTools(
  private val mcpRequestContext: McpRequestContext,
  private val branchesFacade: BranchesFacade,
  private val transactionManager: PlatformTransactionManager,
) : McpToolsProvider {
  companion object {
    private const val PAGE_SIZE = 100
    private val branchControllerClass =
      Class.forName("io.tolgee.ee.api.v2.controllers.branching.BranchController")
    private val createBranchModelClass =
      Class.forName("io.tolgee.ee.api.v2.hateoas.model.branching.CreateBranchModel")
    private const val NEEDS_BRANCHING =
      "Fails with feature_not_enabled when the server does not offer branching (get_project lists BRANCHING in " +
        "enabledFeatures when it does), and with feature_not_enabled_for_project when the project does not use " +
        "branching (get_project: useBranching)."
  }

  private val listBranchesSpec =
    buildSpec(branchControllerClass, "all", "list_branches", Pageable::class.java, String::class.java)
  private val createBranchSpec =
    buildSpec(branchControllerClass, "create", "create_branch", createBranchModelClass)
  private val deleteBranchSpec =
    buildSpec(branchControllerClass, "delete", "delete_branch", Long::class.javaPrimitiveType!!)
  private val previewMergeSpec =
    buildSpec(branchControllerClass, "dryRunMerge", "preview_branch_merge", DryRunMergeBranchRequest::class.java)
  private val resolveConflictsSpec =
    buildSpec(
      branchControllerClass,
      "resolveConflict",
      "resolve_branch_merge_conflicts",
      Long::class.javaPrimitiveType!!,
      ResolveBranchMergeConflictRequest::class.java,
    )
  private val mergeSpec =
    buildSpec(
      branchControllerClass,
      "merge",
      "merge_branch",
      Long::class.javaPrimitiveType!!,
      ApplyBranchMergeRequest::class.java,
    )

  override fun register(registrar: McpToolRegistrar) {
    registrar.addTool(
      "list_branches",
      "List branches",
      McpToolEffect.READ_ONLY,
      "List branches in a Tolgee project. Returns up to 100 results per page. $NEEDS_BRANCHING",
      toolSchema {
        projectId()
        string("search", "Optional: search filter for branch names")
        number("page", "Optional: page number (0-based, default 0)")
      },
      spec = listBranchesSpec,
    ) { request ->
      mcpRequestContext.executeAs(listBranchesSpec, request.arguments.getProjectId()) {
        val search = request.arguments.getString("search")
        val pageNum = request.arguments.getInt("page") ?: 0
        val page =
          branchesFacade.getBranches(
            pageable = PageRequest.of(pageNum, 100, Sort.by("id")),
            search = search,
            literalSearch = true,
          )
        pagedResponse(page) { BranchResult(it.id, it.name, it.isDefault, it.isProtected) }
      }
    }

    registrar.addTool(
      "create_branch",
      "Create branch",
      McpToolEffect.WRITE,
      "Create a new branch in a Tolgee project by forking from an existing branch. $NEEDS_BRANCHING",
      toolSchema {
        projectId()
        string("name", "Name of the new branch", required = true)
        string("originBranch", "Name of the branch to fork from. Give this or originBranchId.")
        number("originBranchId", "ID of the branch to fork from (from list_branches), instead of originBranch")
      },
      spec = createBranchSpec,
    ) { request ->
      mcpRequestContext.executeAs(createBranchSpec, request.arguments.getProjectId()) {
        val name = request.arguments.requireString("name")
        val originBranchId =
          request.arguments.getLong("originBranchId")
            ?: branchesFacade.getActiveBranch(request.arguments.requireString("originBranch")).id
        val branch = branchesFacade.createBranch(name, originBranchId)
        BranchResult(branch.id, branch.name, branch.isDefault, branch.isProtected)
      }
    }

    registrar.addTool(
      "delete_branch",
      "Delete branch",
      McpToolEffect.DESTRUCTIVE,
      "Delete a branch from a Tolgee project, with the keys and translations that exist only in it. " +
        "This cannot be undone. $NEEDS_BRANCHING",
      toolSchema {
        projectId()
        string("branch", "Name of the branch to delete", required = true)
      },
      spec = deleteBranchSpec,
      legacyArguments = { it.renamed("branchName" to "branch") },
    ) { request ->
      mcpRequestContext.executeAs(deleteBranchSpec, request.arguments.getProjectId()) {
        val branchName = request.arguments.requireString("branch")
        executeInNewTransaction(transactionManager) {
          val branch = branchesFacade.getActiveBranch(branchName)
          branchesFacade.deleteBranch(branch.id)
          DeletedBranch(deleted = true)
        }
      }
    }

    registrar.addTool(
      "preview_branch_merge",
      "Preview branch merge",
      McpToolEffect.IDEMPOTENT_WRITE,
      "Show what merging a branch into the branch it was created from would change, without merging it: the keys " +
        "added, updated and deleted, and the conflicts (keys changed in both branches). Returns up to $PAGE_SIZE " +
        "changes per page. The preview is stored and shared with the Tolgee web app, with the resolutions of its " +
        "conflicts. When either branch has changed since, calling this again brings it up to date and gives the " +
        "changes new IDs. Then resolve the conflicts with resolve_branch_merge_conflicts and merge with " +
        "merge_branch. $NEEDS_BRANCHING",
      toolSchema {
        projectId()
        string("branch", "Name of the branch to merge", required = true)
        string(
          "type",
          "Optional: list only the changes of this type",
          enum = BranchKeyMergeChangeType.entries.map { it.name },
        )
        number("page", "Optional: page number (0-based, default 0)")
      },
      spec = previewMergeSpec,
    ) { request ->
      mcpRequestContext.executeAs(previewMergeSpec, request.arguments.getProjectId()) {
        val merge =
          executeInNewTransaction(transactionManager) {
            val merge = branchesFacade.getMerge(getOrCreateMergeId(request.arguments.requireString("branch")))
            if (merge.revisionsMatch) merge else branchesFacade.refreshMerge(merge.id)
          }
        val type = request.arguments.getString("type")?.let { BranchKeyMergeChangeType.valueOf(it) }
        val pageable = PageRequest.of(request.arguments.getInt("page") ?: 0, PAGE_SIZE)
        executeInNewTransaction(transactionManager) {
          BranchMergePreview(
            summary = merge.toSummary(),
            unresolvedConflicts = merge.keyUnresolvedConflictsCount,
            uncompletedTasks = merge.uncompletedTasksCount,
            changes = pagedResponse(branchesFacade.getMergeChanges(merge.id, type, pageable)) { it.toResult() },
          )
        }
      }
    }

    registrar.addTool(
      "resolve_branch_merge_conflicts",
      "Resolve branch merge conflicts",
      McpToolEffect.IDEMPOTENT_WRITE,
      "Choose which side wins in the conflicts of a branch merge. Changes no keys until merge_branch. Call " +
        "preview_branch_merge first: it lists the conflicts, and without it this fails with branch_merge_not_found. " +
        NEEDS_BRANCHING,
      toolSchema {
        projectId()
        string("branch", "Name of the branch to merge", required = true)
        string(
          "resolution",
          "SOURCE keeps the version of the merged branch, TARGET the version of the branch it is merged into",
          required = true,
          enum = BranchKeyMergeResolutionType.entries.map { it.name },
        )
        numberArray(
          "changeIds",
          "Optional: changeId of the conflicts to resolve, from preview_branch_merge. Without it, all conflicts are " +
            "resolved this way, including those already resolved.",
        )
      },
      spec = resolveConflictsSpec,
    ) { request ->
      mcpRequestContext.executeAs(resolveConflictsSpec, request.arguments.getProjectId()) {
        val resolution = BranchKeyMergeResolutionType.valueOf(request.arguments.requireString("resolution"))
        val changeIds = request.arguments.getLongList("changeIds")
        executeInNewTransaction(transactionManager) {
          val mergeId =
            findOpenMergeId(branchesFacade.getActiveBranch(request.arguments.requireString("branch")))
              ?: throw NotFoundException(Message.BRANCH_MERGE_NOT_FOUND)
          if (changeIds == null) {
            branchesFacade.resolveAllMergeConflicts(mergeId, ResolveAllBranchMergeConflictsRequest(resolution))
          }
          changeIds?.forEach {
            branchesFacade.resolveMergeConflict(mergeId, ResolveBranchMergeConflictRequest(it, resolution))
          }
          ResolvedBranchMergeConflicts(branchesFacade.getMerge(mergeId).keyUnresolvedConflictsCount)
        }
      }
    }

    registrar.addTool(
      "merge_branch",
      "Merge branch",
      McpToolEffect.DESTRUCTIVE,
      "Merge a branch into the branch it was created from: adds, updates and deletes keys there. This cannot be " +
        "undone. Preview it with preview_branch_merge first. Merges nothing and fails with " +
        "branch_merge_conflicts_not_resolved, listing up to $PAGE_SIZE of the conflicting keys, when there are " +
        "conflicts left to resolve, and with branch_merge_revision_not_valid when either branch has changed since " +
        "the preview: call preview_branch_merge again. $NEEDS_BRANCHING",
      toolSchema {
        projectId()
        string("branch", "Name of the branch to merge", required = true)
        boolean("deleteBranch", "Optional: delete the branch after the merge (default false)")
      },
      spec = mergeSpec,
    ) { request ->
      mcpRequestContext.executeAs(mergeSpec, request.arguments.getProjectId()) {
        executeInNewTransaction(transactionManager) {
          val merge = branchesFacade.getMerge(getOrCreateMergeId(request.arguments.requireString("branch")))
          if (merge.revisionsMatch && merge.keyUnresolvedConflictsCount > 0) throwConflictsNotResolved(merge.id)
          branchesFacade.applyMerge(merge.id, request.arguments.getBoolean("deleteBranch") ?: false)
          MergedBranch(merged = true, summary = merge.toSummary())
        }
      }
    }
  }

  private fun getOrCreateMergeId(branchName: String): Long {
    val branch = branchesFacade.getActiveBranch(branchName)
    return findOpenMergeId(branch) ?: branchesFacade.createMerge(DryRunMergeBranchRequest(branch.id)).id
  }

  private fun findOpenMergeId(branch: Branch): Long? = branch.lastMerge?.takeUnless { it.isMerged }?.id

  private fun throwConflictsNotResolved(mergeId: Long): Nothing {
    val conflicts =
      branchesFacade.getMergeChanges(mergeId, BranchKeyMergeChangeType.CONFLICT, PageRequest.of(0, PAGE_SIZE))
    throw BadRequestException(
      Message.BRANCH_MERGE_CONFLICTS_NOT_RESOLVED,
      conflicts.content
        .filter { it.resolutionType == null }
        .map { it.toResult() }
        .map { hashMapOf("keyName" to it.keyName, "namespace" to it.namespace) },
    )
  }

  private fun BranchMergeView.toSummary() =
    BranchMergeSummary(
      targetBranch = targetBranch.name,
      addedKeys = keyAdditionsCount,
      updatedKeys = keyModificationsCount,
      deletedKeys = keyDeletionsCount,
      resolvedConflicts = keyResolvedConflictsCount,
    )

  private fun BranchMergeChangeView.toResult(): BranchMergeChangeResult {
    val key = (sourceBranchKey ?: targetBranchKey)!!
    val sourceTexts = sourceBranchKey.textsByLanguage()
    val targetTexts = targetBranchKey.textsByLanguage()
    val languages =
      changedTranslations
        ?: (sourceTexts + targetTexts)
          .filterValues { it != null }
          .keys
          .filter { it in allowedLanguageTags!! }
          .sorted()
    return BranchMergeChangeResult(
      changeId = id,
      type = changeType,
      keyName = key.name,
      namespace = key.namespace?.name,
      resolution = effectiveResolutionType,
      sourceDescription = sourceBranchKey?.keyMeta?.description,
      targetDescription = targetBranchKey?.keyMeta?.description,
      translations = languages.map { BranchMergeTranslation(it, sourceTexts[it], targetTexts[it]) },
    )
  }

  private fun Key?.textsByLanguage(): Map<String, String?> =
    this?.translations.orEmpty().associate { it.language.tag to it.text }
}
