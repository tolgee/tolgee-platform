package io.tolgee.mcp.tools

import io.swagger.v3.oas.annotations.media.Schema
import io.tolgee.api.v2.controllers.branching.BranchesFacade
import io.tolgee.api.v2.controllers.gitIntegration.GitIntegrationFacade
import io.tolgee.api.v2.controllers.gitIntegration.GitRepositoryToConnect
import io.tolgee.constants.Message
import io.tolgee.dtos.request.GitBranchMappingRequest
import io.tolgee.dtos.request.GitBranchMappingSettingsRequest
import io.tolgee.dtos.request.GitPushConfirmation
import io.tolgee.dtos.request.GitRepositoryConnectionRequest
import io.tolgee.exceptions.BadRequestException
import io.tolgee.formats.ExportFormat
import io.tolgee.hateoas.ee.gitIntegration.GitBranchMappingModel
import io.tolgee.hateoas.ee.gitIntegration.GitPreviewFileModel
import io.tolgee.hateoas.ee.gitIntegration.GitRepositoryConnectionModel
import io.tolgee.mcp.McpRequestContext
import io.tolgee.mcp.McpToolsProvider
import io.tolgee.mcp.buildSpec
import io.tolgee.model.gitIntegration.GitProvider
import io.tolgee.model.gitIntegration.GitPullRequestState
import io.tolgee.model.gitIntegration.GitPushMethod
import io.tolgee.model.gitIntegration.GitPushSchedule
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass
import org.springframework.stereotype.Component

data class GitBranchResult(
  @Schema(description = "ID of the branch row, the branchId of the other Git tools") val branchId: Long,
  @Schema(description = "Name of the Tolgee branch, null for the default branch of the project")
  val tolgeeBranch: String?,
  @Schema(description = "The Git branch translations are pushed to") val gitBranch: String,
  @Schema(description = "PULL_REQUEST, PULL_REQUEST_AUTO_MERGE or COMMIT") val pushMethod: String,
  @Schema(
    description =
      "UP_TO_DATE, CHANGES_WAITING, NEVER_PUSHED, PULL_REQUEST_OPEN, PULL_REQUEST_APPROVED, PAUSED, " +
        "PULL_REQUEST_CLOSED or FAILING",
  )
  val state: String,
  @Schema(description = "What the state means and what can be done about it") val stateDetail: String,
  @Schema(description = "Whether changes in Tolgee wait to be pushed") val hasPendingChanges: Boolean,
  @Schema(description = "Address of the pull request, null when there is none") val pullRequestUrl: String?,
  @Schema(description = "Why the last push failed, null when it did not") val error: String?,
)

data class GitRepositoryResult(
  @Schema(description = "ID of the connection, the connectionId of the other Git tools") val connectionId: Long,
  @Schema(description = "GITHUB or GITLAB") val provider: String,
  @Schema(description = "Full name of the repository, owner/name") val repository: String,
  @Schema(description = "Where the translation files are in the repository") val path: String,
  @Schema(description = "Format of the translation files") val format: String,
  @Schema(description = "When changes are pushed by themselves: QUIET, HOURLY, DAILY or MANUAL")
  val pushSchedule: String,
  @Schema(description = "The branches that are pushed") val branches: List<GitBranchResult>,
)

data class GitRepositories(
  @Schema(description = "The Git repositories connected to the project") val repositories: List<GitRepositoryResult>,
)

data class GitPreviewFile(
  @Schema(description = "Path of the file in the repository") val path: String,
  @Schema(description = "Number of keys whose text changes") val changedKeys: Int,
  @Schema(description = "Number of keys that are added") val addedKeys: Int,
  @Schema(description = "Lines the push removes from the file") val removedLines: List<String>,
  @Schema(description = "Lines the push adds to the file") val addedLines: List<String>,
)

data class GitPushPreview(
  @Schema(description = "The files a push would change, empty when there is nothing to push")
  val files: List<GitPreviewFile>,
  @Schema(description = "True when lines were left out to keep the answer small") val truncated: Boolean,
)

data class RemovedGitBranch(
  @Schema(description = "Always true") val removed: Boolean,
)

@Component
@ConditionalOnClass(
  name = ["io.tolgee.ee.api.v2.controllers.gitIntegration.GitRepositoryConnectionController"],
)
class GitMcpTools(
  private val mcpRequestContext: McpRequestContext,
  private val gitFacade: GitIntegrationFacade,
  private val branchesFacade: BranchesFacade,
) : McpToolsProvider {
  companion object {
    private val controller =
      Class.forName("io.tolgee.ee.api.v2.controllers.gitIntegration.GitRepositoryConnectionController")
    private val long = Long::class.javaPrimitiveType!!
    private const val MAX_PREVIEW_LINES = 200
    private const val MAX_PREVIEW_CHARACTERS = 30_000
    private const val MAX_LINE_LENGTH = 500
    private const val NESTED_DELIMITER = '.'
    private const val DEFAULT_COMMIT_MESSAGE = "i18n: update translations"
    private const val NEEDS_GIT =
      "Fails with feature_not_enabled when the plan has no Git integration (get_project lists GIT_INTEGRATION in " +
        "enabledFeatures when it has)."
    private const val IDS = "connectionId and branchId come from list_git_repositories."
  }

  private val listSpec = buildSpec(controller, "listGitRepositoryConnections", "list_git_repositories")
  private val previewSpec = buildSpec(controller, "previewGitPush", "preview_git_push", long, long)
  private val pushSpec =
    buildSpec(controller, "pushToGitBranch", "push_git_branch", long, long, GitPushConfirmation::class.java)
  private val checkSpec =
    buildSpec(controller, "checkGitBranches", "check_git_branches", Boolean::class.javaPrimitiveType!!)
  private val addBranchSpec =
    buildSpec(controller, "addGitBranch", "add_git_branch", long, GitBranchMappingRequest::class.java)
  private val changeBranchSpec =
    buildSpec(
      controller,
      "changeGitBranch",
      "update_git_branch",
      long,
      long,
      GitBranchMappingSettingsRequest::class.java,
    )
  private val removeBranchSpec = buildSpec(controller, "disconnectGitBranch", "remove_git_branch", long, long)
  private val connectSpec =
    buildSpec(controller, "connectGitRepository", "connect_git_repository", GitRepositoryConnectionRequest::class.java)

  override fun register(registrar: McpToolRegistrar) {
    registerSeeAndPush(registrar)
    registerBranches(registrar)
    registerConnect(registrar)
  }

  private fun registerSeeAndPush(registrar: McpToolRegistrar) {
    registrar.addTool(
      "list_git_repositories",
      "List Git repositories",
      McpToolEffect.READ_ONLY,
      "List the Git repositories connected to a Tolgee project, with the state of every branch that is pushed: " +
        "whether changes wait, whether a pull request is open and where, and why pushes are paused or failing.",
      toolSchema { projectId() },
      spec = listSpec,
    ) { request ->
      mcpRequestContext.executeAs(listSpec, request.arguments.getProjectId()) { repositories() }
    }

    registrar.addTool(
      "preview_git_push",
      "Preview a push to Git",
      McpToolEffect.READ_ONLY,
      "Show what a push of a branch would change in the files of the repository, without pushing. " +
        "With an open pull request it shows what the push would add to it. $IDS $NEEDS_GIT",
      toolSchema {
        projectId()
        number("connectionId", "ID of the connected repository", required = true)
        number("branchId", "ID of the branch row", required = true)
      },
      spec = previewSpec,
      openWorld = true,
    ) { request ->
      mcpRequestContext.executeAs(previewSpec, request.arguments.getProjectId()) {
        val arguments = request.arguments
        preview(gitFacade.preview(arguments.requireLong("connectionId"), arguments.requireLong("branchId")).files)
      }
    }

    registrar.addTool(
      "push_git_branch",
      "Push translations to Git",
      McpToolEffect.WRITE,
      "Push the translations of a branch to its Git repository now: it opens or updates a pull request, or commits, " +
        "as the branch is set up. The answer is the state of the branch after the push. A branch in the state " +
        "PULL_REQUEST_APPROVED is pushed only with confirm=approved, which may dismiss the approval. A branch in " +
        "the state PAUSED is pushed only with confirm=replace, which replaces what other people committed or " +
        "changed in Git. Ask the user before sending either. $IDS $NEEDS_GIT",
      toolSchema {
        projectId()
        number("connectionId", "ID of the connected repository", required = true)
        number("branchId", "ID of the branch row", required = true)
        string(
          "confirm",
          "Optional: approved to update an approved pull request, replace to replace the changes of other people",
          enum = listOf("approved", "replace"),
        )
      },
      spec = pushSpec,
      openWorld = true,
    ) { request ->
      mcpRequestContext.executeAs(pushSpec, request.arguments.getProjectId()) {
        val arguments = request.arguments
        val confirmed =
          when (arguments.getString("confirm")) {
            "approved" -> GitPushConfirmation.APPROVED
            "replace" -> GitPushConfirmation.REPLACE_COMMITS
            else -> null
          }
        branch(gitFacade.push(arguments.requireLong("connectionId"), arguments.requireLong("branchId"), confirmed))
      }
    }

    registrar.addTool(
      "check_git_branches",
      "Refresh the state of the Git branches",
      McpToolEffect.IDEMPOTENT_WRITE,
      "Ask the Git provider about the branches of a project now, then list them as list_git_repositories does. " +
        "It finds a pull request that was merged, approved, closed or committed to, and translation files that " +
        "someone changed in Git. $NEEDS_GIT",
      toolSchema { projectId() },
      spec = checkSpec,
      openWorld = true,
    ) { request ->
      mcpRequestContext.executeAs(checkSpec, request.arguments.getProjectId()) {
        gitFacade.check(thorough = true)
        repositories()
      }
    }
  }

  private fun registerBranches(registrar: McpToolRegistrar) {
    registrar.addTool(
      "add_git_branch",
      "Push a Tolgee branch to a Git branch",
      McpToolEffect.WRITE,
      "Start pushing a Tolgee branch to a Git branch of a connected repository. The default branch of the project " +
        "comes with the repository and is not added this way. Needs branching (get_project: useBranching). " +
        "connectionId comes from list_git_repositories. $NEEDS_GIT",
      toolSchema {
        projectId()
        number("connectionId", "ID of the connected repository", required = true)
        string("tolgeeBranch", "Name of the Tolgee branch. Give this or tolgeeBranchId.")
        number("tolgeeBranchId", "ID of the Tolgee branch (from list_branches), instead of tolgeeBranch")
        string("gitBranch", "The Git branch its translations are pushed to", required = true)
        pushMethod("Optional: how the branch is pushed, PULL_REQUEST when left out")
      },
      spec = addBranchSpec,
    ) { request ->
      mcpRequestContext.executeAs(addBranchSpec, request.arguments.getProjectId()) {
        val arguments = request.arguments
        val dto =
          GitBranchMappingRequest().apply {
            tolgeeBranchId =
              arguments.getLong("tolgeeBranchId")
                ?: branchesFacade.getActiveBranch(arguments.requireString("tolgeeBranch")).id
            gitBranch = arguments.requireString("gitBranch")
            pushMethod = arguments.getPushMethod()
          }
        branch(gitFacade.addBranch(arguments.requireLong("connectionId"), dto))
      }
    }

    registrar.addTool(
      "update_git_branch",
      "Change the Git branch or the push method",
      McpToolEffect.WRITE,
      "Change the Git branch a Tolgee branch is pushed to, or how it is pushed. A changed Git branch starts the " +
        "row again under a new branchId, which the answer holds. A branch switched to COMMIT gives up its open " +
        "pull request. $IDS $NEEDS_GIT",
      toolSchema {
        projectId()
        number("connectionId", "ID of the connected repository", required = true)
        number("branchId", "ID of the branch row", required = true)
        string("gitBranch", "The Git branch its translations are pushed to", required = true)
        pushMethod("Optional: how the branch is pushed, unchanged when left out")
      },
      spec = changeBranchSpec,
      openWorld = true,
    ) { request ->
      mcpRequestContext.executeAs(changeBranchSpec, request.arguments.getProjectId()) {
        val arguments = request.arguments
        val dto =
          GitBranchMappingSettingsRequest().apply {
            gitBranch = arguments.requireString("gitBranch")
            pushMethod = arguments.getPushMethod()
          }
        branch(gitFacade.changeBranch(arguments.requireLong("connectionId"), arguments.requireLong("branchId"), dto))
      }
    }

    registrar.addTool(
      "remove_git_branch",
      "Stop pushing a Tolgee branch",
      McpToolEffect.WRITE,
      "Stop pushing a Tolgee branch to a Git repository. Nothing is deleted in Git or in Tolgee, and the branch " +
        "can be added again. The default branch cannot be removed: it goes with the repository. $IDS",
      toolSchema {
        projectId()
        number("connectionId", "ID of the connected repository", required = true)
        number("branchId", "ID of the branch row", required = true)
      },
      spec = removeBranchSpec,
    ) { request ->
      mcpRequestContext.executeAs(removeBranchSpec, request.arguments.getProjectId()) {
        val arguments = request.arguments
        gitFacade.removeBranch(arguments.requireLong("connectionId"), arguments.requireLong("branchId"))
        RemovedGitBranch(removed = true)
      }
    }
  }

  private fun registerConnect(registrar: McpToolRegistrar) {
    registrar.addTool(
      "connect_git_repository",
      "Connect a Git repository",
      McpToolEffect.WRITE,
      "Connect a Git repository to a Tolgee project, so that translations are pushed to it. Works for a " +
        "repository the organization can already reach. Otherwise it fails with git_repository_not_allowed: " +
        "someone then has to sign in on GitHub, or add a GitLab access token, on the Git tab of the project in " +
        "Tolgee first. Look at the translation files of the repository to give the path and the format. With an " +
        "automatic pushSchedule the first pull request opens right away. $NEEDS_GIT",
      toolSchema {
        projectId()
        string("repository", "Full name of the repository, owner/name", required = true)
        string(
          "provider",
          "Optional: GITHUB or GITLAB, needed only when both have a repository of that name",
          enum = GitProvider.entries.map { it.name },
        )
        string(
          "path",
          "Where the translation files are: the file of one language (i18n/en.json) or a path with the " +
            "placeholders {languageTag} and {namespace} (i18n/{namespace}/{languageTag}.json)",
          required = true,
        )
        string(
          "format",
          "Optional: format of the files, JSON when left out",
          enum = ExportFormat.entries.map { it.name },
        )
        string(
          "gitLabUrl",
          "Optional: address of the GitLab the repository is on, needed only when two have a repository of that name",
        )
        string(
          "jsonKeys",
          "Optional, for JSON files: nested when a dotted key is a nested object, flat when it is one name. " +
            "When left out it follows the files in the repository, and is nested when there are none yet",
          enum = listOf("nested", "flat"),
        )
        string("gitBranch", "Optional: the Git branch to push to, the default branch of the repository when left out")
        pushMethod("Optional: how the branch is pushed, PULL_REQUEST when left out")
        string(
          "pushSchedule",
          "Optional: when changes are pushed by themselves, QUIET (soon after translations change) when left out",
          enum = GitPushSchedule.entries.map { it.name },
        )
        string("commitMessage", "Optional: message of the commits and title of the pull request")
      },
      spec = connectSpec,
      openWorld = true,
    ) { request ->
      mcpRequestContext.executeAs(connectSpec, request.arguments.getProjectId()) {
        repository(gitFacade.connect(connectRequest(request.arguments)))
      }
    }
  }

  private fun connectRequest(arguments: Map<String, Any?>): GitRepositoryConnectionRequest {
    val repository = repositoryToConnect(arguments)
    val branch = arguments.getString("gitBranch") ?: repository.defaultBranch.orEmpty()
    val path = arguments.requireString("path")
    val format = arguments.getString("format")?.let { ExportFormat.valueOf(it) } ?: ExportFormat.JSON
    return GitRepositoryConnectionRequest().apply {
      provider = repository.provider
      repositoryId = repository.repositoryId
      accessTokenId = repository.accessTokenId
      gitBranch = branch
      this.path = path
      this.format = format
      structureDelimiter = structureDelimiterOf(arguments, repository, branch, path, format)
      pushMethod = arguments.getPushMethod() ?: GitPushMethod.PULL_REQUEST
      pushSchedule = arguments.getString("pushSchedule")?.let { GitPushSchedule.valueOf(it) } ?: GitPushSchedule.QUIET
      commitMessage = arguments.getString("commitMessage") ?: DEFAULT_COMMIT_MESSAGE
    }
  }

  private fun repositoryToConnect(arguments: Map<String, Any?>): GitRepositoryToConnect {
    val name = arguments.requireString("repository")
    val gitLabUrl = arguments.getString("gitLabUrl")?.trimEnd('/')
    val found =
      gitFacade
        .findConnectable(name, arguments.getString("provider")?.let { GitProvider.valueOf(it) })
        .filter { gitLabUrl == null || it.baseUrl?.trimEnd('/') == gitLabUrl }
    if (found.isEmpty()) throw BadRequestException(Message.GIT_REPOSITORY_NOT_ALLOWED, listOf(name))
    if (found.map { it.provider }.distinct().size > 1) {
      invalidArgument("provider", "more than one provider has $name: ${found.map { it.provider }}")
    }
    if (found.size > 1) invalidArgument("gitLabUrl", "more than one GitLab has $name: ${found.map { it.baseUrl }}")
    return found.single()
  }

  /** Flat files that are connected as nested get every dotted key again, as a nested object. */
  private fun structureDelimiterOf(
    arguments: Map<String, Any?>,
    repository: GitRepositoryToConnect,
    branch: String,
    path: String,
    format: ExportFormat,
  ): Char? {
    return when (arguments.getString("jsonKeys")) {
      "nested" -> NESTED_DELIMITER
      "flat" -> null
      else -> gitFacade.guessStructureDelimiter(repository, branch, path, format)
    }
  }

  private fun SchemaBuilder.pushMethod(description: String) {
    string("pushMethod", description, enum = GitPushMethod.entries.map { it.name })
  }

  private fun Map<String, Any?>.getPushMethod() = getString("pushMethod")?.let { GitPushMethod.valueOf(it) }

  private fun repositories() = GitRepositories(gitFacade.getConnections().map { repository(it) })

  private fun repository(model: GitRepositoryConnectionModel): GitRepositoryResult {
    return GitRepositoryResult(
      connectionId = model.id,
      provider = model.provider.name,
      repository = model.repositoryFullName,
      path = model.path,
      format = model.format.name,
      pushSchedule = model.pushSchedule.name,
      branches = model.branches.map { branch(it) },
    )
  }

  private fun branch(model: GitBranchMappingModel): GitBranchResult {
    val (state, detail) = stateOf(model)
    return GitBranchResult(
      branchId = model.id,
      tolgeeBranch = model.tolgeeBranchName,
      gitBranch = model.gitBranch,
      pushMethod = model.pushMethod.name,
      state = state,
      stateDetail = detail,
      hasPendingChanges = model.hasPendingChanges,
      pullRequestUrl = model.pullRequestUrl.takeIf { model.pullRequestState?.isOpen == true },
      error = model.lastError?.code,
    )
  }

  /** The order follows the row of the branch in the app, so an agent reads the state a person sees there. */
  private fun stateOf(model: GitBranchMappingModel): Pair<String, String> {
    val pullRequest = model.pullRequestState
    if (model.lastError != null) {
      return "FAILING" to "The last push failed: ${model.lastErrorDetail ?: model.lastError?.code}."
    }
    if (pullRequest == GitPullRequestState.PAUSED) {
      return "PAUSED" to "Someone committed to the pull request. Pushing with confirm=replace replaces their commits."
    }
    if (model.changedInGit) {
      return "PAUSED" to
        "Someone changed the translation files in Git. Pushing with confirm=replace replaces their changes; " +
        "preview_git_push shows which."
    }
    if (pullRequest == GitPullRequestState.APPROVED) {
      return "PULL_REQUEST_APPROVED" to
        "The pull request is approved and is not updated by itself. Pushing with confirm=approved updates it " +
        "and may dismiss the approval."
    }
    if (model.lastPushedAt == null) return "NEVER_PUSHED" to "Nothing was pushed yet."
    if (pullRequest == GitPullRequestState.CLOSED && !model.hasPendingChanges) {
      return "PULL_REQUEST_CLOSED" to "The pull request was closed without merging. A new one opens on new changes."
    }
    if (pullRequest == GitPullRequestState.OPEN) {
      val waiting = "Changes wait to be pushed to it.".takeIf { model.hasPendingChanges }
      return "PULL_REQUEST_OPEN" to listOfNotNull("A pull request is open.", waiting).joinToString(" ")
    }
    if (model.hasPendingChanges) return "CHANGES_WAITING" to "Changes in Tolgee wait to be pushed."
    return "UP_TO_DATE" to "Nothing waits to be pushed."
  }

  private fun preview(files: List<GitPreviewFileModel>): GitPushPreview {
    val budget = PreviewBudget()
    val previewed =
      files.map { file ->
        if (file.tooLarge) budget.truncated = true
        val (removed, added) = changedLines(file.before.orEmpty().lines(), file.after.orEmpty().lines())
        GitPreviewFile(
          path = file.path,
          changedKeys = file.changedKeys,
          addedKeys = file.addedKeys,
          removedLines = budget.take(removed),
          addedLines = budget.take(added),
        )
      }
    return GitPushPreview(previewed, budget.truncated)
  }

  /** What still fits into one tool answer, counted over all files of the preview. */
  private class PreviewBudget {
    var truncated = false
    private var lines = MAX_PREVIEW_LINES
    private var characters = MAX_PREVIEW_CHARACTERS

    fun take(all: List<String>): List<String> {
      val taken = mutableListOf<String>()
      for (line in all) {
        val shown = line.take(MAX_LINE_LENGTH)
        if (lines == 0 || characters < shown.length) break
        lines -= 1
        characters -= shown.length
        if (shown.length < line.length) truncated = true
        taken += shown
      }
      if (taken.size < all.size) truncated = true
      return taken
    }
  }
}

private const val MAX_DIFFED_CELLS = 2_000_000

/**
 * The lines only [before] has and the lines only [after] has, as a line diff tells them: a line
 * that also stands somewhere else in the file still counts. A change too large to compare line
 * by line is given whole.
 */
internal fun changedLines(
  before: List<String>,
  after: List<String>,
): Pair<List<String>, List<String>> {
  val head = before.zip(after).takeWhile { (a, b) -> a == b }.size
  val tail =
    before
      .drop(head)
      .asReversed()
      .zip(after.drop(head).asReversed())
      .takeWhile { (a, b) -> a == b }
      .size
  val old = before.subList(head, before.size - tail)
  val new = after.subList(head, after.size - tail)
  if (old.size.toLong() * new.size > MAX_DIFFED_CELLS) return old to new
  val common = commonLines(old, new)
  return old.filterIndexed { index, _ -> index !in common.first } to
    new.filterIndexed { index, _ -> index !in common.second }
}

/** The indexes of a longest common subsequence of lines, in [old] and in [new]. */
private fun commonLines(
  old: List<String>,
  new: List<String>,
): Pair<Set<Int>, Set<Int>> {
  val lengths = Array(old.size + 1) { IntArray(new.size + 1) }
  for (i in old.indices.reversed()) {
    for (j in new.indices.reversed()) {
      lengths[i][j] = longestFrom(lengths, old[i] == new[j], i, j)
    }
  }
  val inOld = mutableSetOf<Int>()
  val inNew = mutableSetOf<Int>()
  var i = 0
  var j = 0
  while (i < old.size && j < new.size) {
    val same = old[i] == new[j]
    if (same) {
      inOld += i
      inNew += j
    }
    val down = lengths[i + 1][j] >= lengths[i][j + 1]
    if (same || down) i += 1
    if (same || !down) j += 1
  }
  return inOld to inNew
}

private fun longestFrom(
  lengths: Array<IntArray>,
  same: Boolean,
  i: Int,
  j: Int,
): Int {
  if (same) return lengths[i + 1][j + 1] + 1
  return maxOf(lengths[i + 1][j], lengths[i][j + 1])
}
