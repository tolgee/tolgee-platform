package io.tolgee.mcp.tools

import io.modelcontextprotocol.spec.McpSchema.CallToolResult
import io.tolgee.api.v2.controllers.keys.KeyFacade
import io.tolgee.api.v2.controllers.translation.TranslationCommentController
import io.tolgee.api.v2.controllers.translation.TranslationFacade
import io.tolgee.api.v2.controllers.translation.TranslationsController
import io.tolgee.constants.Message
import io.tolgee.dtos.request.translation.comment.TranslationCommentWithLangKeyDto
import io.tolgee.exceptions.BadRequestException
import io.tolgee.mcp.McpRequestContext
import io.tolgee.mcp.McpToolsProvider
import io.tolgee.mcp.buildSpec
import io.tolgee.model.enums.AssignableTranslationState
import io.tolgee.model.enums.TranslationCommentState
import io.tolgee.model.key.Key
import io.tolgee.model.translation.Translation
import io.tolgee.model.translation.TranslationComment
import io.tolgee.util.executeInNewTransaction
import org.springframework.data.domain.PageRequest
import org.springframework.stereotype.Component
import org.springframework.transaction.PlatformTransactionManager
import tools.jackson.databind.ObjectMapper

/** Tools offered only on the linguist endpoint; see [io.tolgee.mcp.McpEndpoint]. */
@Component
class LinguistMcpTools(
  private val mcpRequestContext: McpRequestContext,
  private val keyFacade: KeyFacade,
  private val translationFacade: TranslationFacade,
  private val objectMapper: ObjectMapper,
  private val transactionManager: PlatformTransactionManager,
) : McpToolsProvider {
  private val setStateSpec = buildSpec(TranslationsController::setTranslationState, "set_translation_state")
  private val setOutdatedSpec = buildSpec(TranslationsController::setOutdated, "set_translation_outdated")
  private val addCommentSpec =
    buildSpec(
      TranslationCommentController::class.java,
      "create",
      "add_translation_comment",
      TranslationCommentWithLangKeyDto::class.java,
    )
  private val listCommentsSpec = buildSpec(TranslationCommentController::getAll, "list_translation_comments")
  private val setCommentStateSpec =
    buildSpec(TranslationCommentController::setState, "set_translation_comment_resolved")

  override fun register(registrar: McpToolRegistrar) {
    registrar.addTool(
      "set_translation_state",
      "Set translation state",
      McpToolEffect.DESTRUCTIVE,
      "Mark a translation as REVIEWED, or move it back to TRANSLATED. The translation must already exist.",
      translationSchema {
        string("state", "TRANSLATED or REVIEWED", required = true)
      },
      spec = setStateSpec,
    ) { request ->
      mcpRequestContext.executeAs(setStateSpec, request.arguments.getProjectId()) {
        withKey(request.arguments) { key, languageTag ->
          val state =
            AssignableTranslationState.entries.find { it.name == request.arguments.requireString("state") }
              ?: throw BadRequestException(Message.REQUEST_VALIDATION_ERROR, listOf("state"))
          translationResult(translationFacade.setState(key, languageTag, state))
        }
      }
    }

    registrar.addTool(
      "set_translation_outdated",
      "Set translation outdated flag",
      McpToolEffect.DESTRUCTIVE,
      "Set or clear the outdated flag of a translation. Tolgee sets the flag itself when the base text changes; " +
        "clear it after checking the translation, or set it to ask for another check.",
      translationSchema {
        boolean("outdated", "true to flag the translation as outdated, false to clear the flag", required = true)
      },
      spec = setOutdatedSpec,
    ) { request ->
      mcpRequestContext.executeAs(setOutdatedSpec, request.arguments.getProjectId()) {
        withKey(request.arguments) { key, languageTag ->
          val outdated =
            request.arguments.getBoolean("outdated")
              ?: throw BadRequestException(Message.REQUEST_VALIDATION_ERROR, listOf("outdated"))
          translationResult(translationFacade.setOutdated(key, languageTag, outdated))
        }
      }
    }

    registrar.addTool(
      "add_translation_comment",
      "Add translation comment",
      McpToolEffect.ADDITIVE,
      "Add a comment to a translation, e.g. a question about the text or a note for the reviewer. " +
        "The comment is created as needing resolution.",
      translationSchema {
        string("text", "The comment text", required = true)
      },
      spec = addCommentSpec,
    ) { request ->
      mcpRequestContext.executeAs(addCommentSpec, request.arguments.getProjectId()) {
        withKey(request.arguments) { key, languageTag ->
          commentResult(translationFacade.addComment(key, languageTag, request.arguments.requireString("text")))
        }
      }
    }

    registrar.addTool(
      "list_translation_comments",
      "List translation comments",
      McpToolEffect.READ_ONLY,
      "List the comments of a translation. Returns up to 100 comments per page.",
      translationSchema {
        number("page", "Optional: page number (0-based, default 0)")
      },
      spec = listCommentsSpec,
    ) { request ->
      mcpRequestContext.executeAs(listCommentsSpec, request.arguments.getProjectId()) {
        withKey(request.arguments) { key, languageTag ->
          val page = PageRequest.of(request.arguments.getInt("page") ?: 0, 100)
          val comments = translationFacade.getComments(key, languageTag, page)
          textResult(objectMapper.writeValueAsString(pagedResponse(comments, ::commentMap)))
        }
      }
    }

    registrar.addTool(
      "set_translation_comment_resolved",
      "Resolve translation comment",
      McpToolEffect.DESTRUCTIVE,
      "Mark a translation comment as resolved, or as needing resolution again. " +
        "Get the comment ID from list_translation_comments.",
      translationSchema {
        number("commentId", "ID of the comment", required = true)
        boolean("resolved", "true to resolve the comment, false to reopen it", required = true)
      },
      spec = setCommentStateSpec,
    ) { request ->
      mcpRequestContext.executeAs(setCommentStateSpec, request.arguments.getProjectId()) {
        withKey(request.arguments) { key, languageTag ->
          val resolved =
            request.arguments.getBoolean("resolved")
              ?: throw BadRequestException(Message.REQUEST_VALIDATION_ERROR, listOf("resolved"))
          commentResult(
            translationFacade.setCommentResolved(
              key,
              languageTag,
              request.arguments.requireLong("commentId"),
              resolved,
            ),
          )
        }
      }
    }
  }

  private fun translationSchema(extra: SchemaBuilder.() -> Unit) =
    toolSchema {
      projectId()
      string("keyName", "The translation key name", required = true)
      string("languageTag", "Tag of the translation's language (e.g. 'de')", required = true)
      extra()
      string("namespace", "Optional: namespace of the key")
      string("branch", "Optional: branch name")
    }

  private fun withKey(
    arguments: Map<String, Any?>,
    block: (Key, String) -> CallToolResult,
  ): CallToolResult =
    executeInNewTransaction(transactionManager) {
      val key =
        keyFacade.find(
          name = arguments.requireString("keyName"),
          namespace = arguments.getString("namespace"),
          branch = arguments.getString("branch"),
        ) ?: return@executeInNewTransaction errorResult("Key not found")
      block(key, arguments.requireString("languageTag"))
    }

  private fun translationResult(translation: Translation): CallToolResult =
    textResult(
      objectMapper.writeValueAsString(
        mapOf(
          "languageTag" to translation.language.tag,
          "text" to translation.text,
          "state" to translation.state.name,
          "outdated" to translation.outdated,
        ),
      ),
    )

  private fun commentMap(comment: TranslationComment) =
    mapOf(
      "id" to comment.id,
      "text" to comment.text,
      "resolved" to (comment.state == TranslationCommentState.RESOLVED),
      "state" to comment.state.name,
    )

  private fun commentResult(comment: TranslationComment): CallToolResult =
    textResult(objectMapper.writeValueAsString(commentMap(comment)))
}
