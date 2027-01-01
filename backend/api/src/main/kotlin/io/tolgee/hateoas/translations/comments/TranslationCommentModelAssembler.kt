package io.tolgee.hateoas.translations.comments

import io.tolgee.api.v2.controllers.translation.TranslationCommentController
import io.tolgee.hateoas.userAccount.SimpleUserAccountModelAssembler
import io.tolgee.model.UserAccount
import io.tolgee.model.translation.TranslationComment
import io.tolgee.service.security.UserAccountService
import io.tolgee.service.translation.CommentMentions
import org.springframework.hateoas.server.RepresentationModelAssembler
import org.springframework.hateoas.server.mvc.RepresentationModelAssemblerSupport
import org.springframework.stereotype.Component
import java.util.Date

@Component
class TranslationCommentModelAssembler(
  private val simpleUserAccountModelAssembler: SimpleUserAccountModelAssembler,
  private val userAccountService: UserAccountService,
) : RepresentationModelAssemblerSupport<TranslationComment, TranslationCommentModel>(
    TranslationCommentController::class.java,
    TranslationCommentModel::class.java,
  ) {
  override fun toModel(entity: TranslationComment): TranslationCommentModel =
    toModel(entity, findMentionedUsers(listOf(entity)))

  fun forPage(
    comments: Collection<TranslationComment>,
  ): RepresentationModelAssembler<TranslationComment, TranslationCommentModel> {
    val users = findMentionedUsers(comments)
    return RepresentationModelAssembler { toModel(it, users) }
  }

  /** The comments are of one translation, so of one project. */
  private fun findMentionedUsers(comments: Collection<TranslationComment>): Map<Long, UserAccount> {
    val project =
      comments
        .firstOrNull()
        ?.translation
        ?.key
        ?.project ?: return emptyMap()
    return userAccountService.findMentionedUsers(project.id, project.public, comments.joinToString(" ") { it.text })
  }

  private fun toModel(
    entity: TranslationComment,
    users: Map<Long, UserAccount>,
  ): TranslationCommentModel {
    return TranslationCommentModel(
      id = entity.id,
      text = entity.text,
      state = entity.state,
      author = entity.author.let { simpleUserAccountModelAssembler.toModel(it) },
      createdAt = entity.createdAt ?: Date(),
      updatedAt = entity.updatedAt ?: Date(),
      mentionedUsers =
        CommentMentions
          .userIds(entity.text)
          .mapNotNull { users[it] }
          .map { simpleUserAccountModelAssembler.toModel(it) },
    )
  }
}
