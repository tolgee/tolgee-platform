package io.tolgee.mcp.tools

import io.tolgee.api.v2.controllers.branching.BranchesFacade
import io.tolgee.mcp.McpRequestContext
import io.tolgee.mcp.McpToolsProvider
import io.tolgee.mcp.buildSpec
import io.tolgee.util.executeInNewTransaction
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass
import org.springframework.data.domain.PageRequest
import org.springframework.data.domain.Pageable
import org.springframework.data.domain.Sort
import org.springframework.stereotype.Component
import org.springframework.transaction.PlatformTransactionManager
import tools.jackson.databind.ObjectMapper

@Component
@ConditionalOnClass(name = ["io.tolgee.ee.service.branching.BranchServiceImpl"])
class BranchMcpTools(
  private val mcpRequestContext: McpRequestContext,
  private val branchesFacade: BranchesFacade,
  private val objectMapper: ObjectMapper,
  private val transactionManager: PlatformTransactionManager,
) : McpToolsProvider {
  companion object {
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
      output = pagedOutputSchema("The branches of this page") { branchFields() },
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
        val result =
          pagedResponse(page) { branch ->
            mapOf(
              "id" to branch.id,
              "name" to branch.name,
              "isDefault" to branch.isDefault,
              "isProtected" to branch.isProtected,
            )
          }
        textResult(objectMapper.writeValueAsString(result))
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
      output = outputSchema { branchFields() },
    ) { request ->
      mcpRequestContext.executeAs(createBranchSpec, request.arguments.getProjectId()) {
        val name = request.arguments.requireString("name")
        val originBranchId =
          request.arguments.getLong("originBranchId")
            ?: branchesFacade.getActiveBranch(request.arguments.requireString("originBranch")).id
        val branch = branchesFacade.createBranch(name, originBranchId)
        val result =
          mapOf(
            "id" to branch.id,
            "name" to branch.name,
            "isDefault" to branch.isDefault,
            "isProtected" to branch.isProtected,
          )
        textResult(objectMapper.writeValueAsString(result))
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
      output = outputSchema { boolean("deleted", "Always true") },
      legacyArguments = { it.renamed("branchName" to "branch") },
    ) { request ->
      mcpRequestContext.executeAs(deleteBranchSpec, request.arguments.getProjectId()) {
        val branchName = request.arguments.requireString("branch")
        executeInNewTransaction(transactionManager) {
          val branch = branchesFacade.getActiveBranch(branchName)
          branchesFacade.deleteBranch(branch.id)
          textResult(objectMapper.writeValueAsString(mapOf("deleted" to true)))
        }
      }
    }
  }
}
