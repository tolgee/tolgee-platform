package io.tolgee.mcp.tools

import io.tolgee.api.v2.controllers.TagsController
import io.tolgee.api.v2.controllers.TagsFacade
import io.tolgee.api.v2.controllers.keys.KeyFacade
import io.tolgee.mcp.McpRequestContext
import io.tolgee.mcp.McpToolsProvider
import io.tolgee.mcp.buildSpec
import io.tolgee.util.executeInNewTransaction
import org.springframework.data.domain.PageRequest
import org.springframework.data.domain.Sort
import org.springframework.stereotype.Component
import org.springframework.transaction.PlatformTransactionManager
import tools.jackson.databind.ObjectMapper

@Component
class TagMcpTools(
  private val mcpRequestContext: McpRequestContext,
  private val tagsFacade: TagsFacade,
  private val keyFacade: KeyFacade,
  private val objectMapper: ObjectMapper,
  private val transactionManager: PlatformTransactionManager,
) : McpToolsProvider {
  private val listTagsSpec = buildSpec(TagsController::getAll, "list_tags")
  private val tagKeysSpec = buildSpec(TagsController::tagKey, "tag_keys")
  private val untagKeysSpec = buildSpec(TagsController::removeTag, "untag_keys")

  override fun register(registrar: McpToolRegistrar) {
    registrar.addTool(
      "list_tags",
      "List tags",
      McpToolEffect.READ_ONLY,
      "List all tags used in a Tolgee project. Returns up to 1000 results per page.",
      toolSchema {
        projectId()
        string("search", "Optional: search filter for tag names")
        number("page", "Optional: page number (0-based, default 0)")
      },
      spec = listTagsSpec,
      output =
        pagedOutputSchema("The tags of this page") {
          number("id", "ID of the tag")
          string("name", "Name of the tag")
        },
    ) { request ->
      mcpRequestContext.executeAs(listTagsSpec, request.arguments.getProjectId()) {
        val search = request.arguments.getString("search")
        val pageNum = request.arguments.getInt("page") ?: 0
        val tags =
          tagsFacade.getProjectTags(
            search = search,
            pageable = PageRequest.of(pageNum, 1000, Sort.by("name")),
            literalSearch = true,
          )
        val result =
          pagedResponse(tags) { tag ->
            mapOf(
              "id" to tag.id,
              "name" to tag.name,
            )
          }
        textResult(objectMapper.writeValueAsString(result))
      }
    }

    registrar.addTool(
      "tag_keys",
      "Tag keys",
      McpToolEffect.IDEMPOTENT_WRITE,
      "Add tags to translation keys. Creates tags if they don't exist.",
      toolSchema {
        projectId()
        stringArray("keyNames", "Names of the keys to tag", required = true)
        stringArray("tags", "Names of the tags to add", required = true)
        string("namespace", "Optional: namespace of the keys")
        string("branch", "Optional: branch name")
      },
      spec = tagKeysSpec,
      output =
        outputSchema {
          boolean("tagged", "Always true")
          number("keyCount", "Number of keys given")
          stringArray("tags", "The tags given")
        },
    ) { request ->
      mcpRequestContext.executeAs(tagKeysSpec, request.arguments.getProjectId()) {
        val keyNames = request.arguments.requireStringList("keyNames")
        val tags = request.arguments.requireStringList("tags")
        val namespace = request.arguments.getString("namespace")
        val branch = request.arguments.getString("branch")

        executeInNewTransaction(transactionManager) {
          val keys = keyFacade.getByNames(keyNames, namespace, branch)
          tagsFacade.tagKeysById(keys.associate { key -> key.id to tags })
          textResult(
            objectMapper.writeValueAsString(
              mapOf(
                "tagged" to true,
                "keyCount" to keys.size,
                "tags" to tags,
              ),
            ),
          )
        }
      }
    }

    registrar.addTool(
      "untag_keys",
      "Untag keys",
      McpToolEffect.IDEMPOTENT_WRITE,
      "Remove tags from translation keys. Tags a key does not have are ignored. " +
        "A tag left on no key is removed from the project.",
      toolSchema {
        projectId()
        stringArray("keyNames", "Names of the keys to remove the tags from", required = true)
        stringArray("tags", "Names of the tags to remove", required = true)
        string("namespace", "Optional: namespace of the keys")
        string("branch", "Optional: branch name")
      },
      spec = untagKeysSpec,
      output =
        outputSchema {
          boolean("untagged", "Always true")
          number("keyCount", "Number of keys given")
          stringArray("tags", "The tags given")
        },
    ) { request ->
      mcpRequestContext.executeAs(untagKeysSpec, request.arguments.getProjectId()) {
        val keyNames = request.arguments.requireStringList("keyNames")
        val tags = request.arguments.requireStringList("tags")
        val namespace = request.arguments.getString("namespace")
        val branch = request.arguments.getString("branch")

        executeInNewTransaction(transactionManager) {
          val keys = keyFacade.getByNames(keyNames, namespace, branch)
          tagsFacade.untagKeysById(keys.associate { key -> key.id to tags })
          textResult(
            objectMapper.writeValueAsString(
              mapOf(
                "untagged" to true,
                "keyCount" to keys.size,
                "tags" to tags,
              ),
            ),
          )
        }
      }
    }
  }
}
