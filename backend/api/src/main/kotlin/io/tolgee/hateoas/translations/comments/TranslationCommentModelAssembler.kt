package io.tolgee.hateoas.translations.comments

import io.tolgee.api.v2.controllers.translation.TranslationCommentController
import io.tolgee.hateoas.userAccount.SimpleUserAccountModelAssembler
import io.tolgee.model.UserAccount
import io.tolgee.model.translation.TranslationComment
import io.tolgee.service.translation.TranslationCommentService
import org.springframework.hateoas.server.RepresentationModelAssembler
import org.springframework.hateoas.server.mvc.RepresentationModelAssemblerSupport
import org.springframework.stereotype.Component
import java.util.Date

@Component
class TranslationCommentModelAssembler(
  private val simpleUserAccountModelAssembler: SimpleUserAccountModelAssembler,
  private val translationCommentService: TranslationCommentService,
) : RepresentationModelAssemblerSupport<TranslationComment, TranslationCommentModel>(
    TranslationCommentController::class.java,
    TranslationCommentModel::class.java,
  ) {
  override fun toModel(entity: TranslationComment): TranslationCommentModel =
    toModel(entity, translationCommentService.findMentionedUsersByCommentId(listOf(entity)))

  fun forPage(
    comments: Collection<TranslationComment>,
  ): RepresentationModelAssembler<TranslationComment, TranslationCommentModel> {
    val mentionedUsers = translationCommentService.findMentionedUsersByCommentId(comments)
    return RepresentationModelAssembler { toModel(it, mentionedUsers) }
  }

  private fun toModel(
    entity: TranslationComment,
    mentionedUsers: Map<Long, List<UserAccount>>,
  ): TranslationCommentModel {
    return TranslationCommentModel(
      id = entity.id,
      text = entity.text,
      state = entity.state,
      author = entity.author.let { simpleUserAccountModelAssembler.toModel(it) },
      createdAt = entity.createdAt ?: Date(),
      updatedAt = entity.updatedAt ?: Date(),
      mentionedUsers = mentionedUsers[entity.id].orEmpty().map { simpleUserAccountModelAssembler.toModel(it) },
    )
  }
}
