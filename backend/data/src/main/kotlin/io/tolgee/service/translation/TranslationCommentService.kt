package io.tolgee.service.translation

import io.tolgee.constants.Message
import io.tolgee.dtos.request.translation.comment.ITranslationCommentDto
import io.tolgee.dtos.request.translation.comment.TranslationCommentDto
import io.tolgee.exceptions.BadRequestException
import io.tolgee.exceptions.NotFoundException
import io.tolgee.model.UserAccount
import io.tolgee.model.enums.TranslationCommentState
import io.tolgee.model.translation.Translation
import io.tolgee.model.translation.TranslationComment
import io.tolgee.repository.translation.TranslationCommentRepository
import io.tolgee.service.notification.comment.CommentNotifier
import io.tolgee.service.security.UserAccountService
import jakarta.persistence.EntityManager
import org.springframework.context.annotation.Lazy
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class TranslationCommentService(
  private val translationCommentRepository: TranslationCommentRepository,
  private val entityManager: EntityManager,
  @Lazy
  private val commentNotifier: CommentNotifier,
  @Lazy
  private val userAccountService: UserAccountService,
) {
  @Transactional
  fun create(
    dto: ITranslationCommentDto,
    translation: Translation,
    author: UserAccount,
  ): TranslationComment {
    return TranslationComment(
      text = withMentionableTokensOnly(dto.text, translation),
      state = dto.state,
      translation = translation,
    ).let {
      it.author = author
      create(it).also { comment -> commentNotifier.notify(comment) }
    }
  }

  fun findAllForNotifications(ids: Collection<Long>): List<TranslationComment> =
    translationCommentRepository.findAllForNotifications(ids)

  @Transactional
  fun find(id: Long): TranslationComment? {
    return translationCommentRepository.findById(id).orElse(null)
  }

  @Transactional
  fun find(
    projectId: Long,
    translationId: Long,
    commentId: Long,
  ): TranslationComment? {
    return translationCommentRepository.find(projectId, translationId, commentId)
  }

  @Transactional
  fun get(
    projectId: Long,
    translationId: Long,
    commentId: Long,
  ): TranslationComment {
    return find(projectId, translationId, commentId) ?: throw NotFoundException()
  }

  @Transactional
  fun findWithAuthorFetched(
    projectId: Long,
    translationId: Long,
    commentId: Long,
  ): TranslationComment? {
    return translationCommentRepository.findWithFetchedAuthor(projectId, translationId, commentId)
  }

  @Transactional
  fun getWithAuthorFetched(
    projectId: Long,
    translationId: Long,
    commentId: Long,
  ): TranslationComment {
    return findWithAuthorFetched(projectId, translationId, commentId) ?: throw NotFoundException()
  }

  @Transactional
  fun update(
    dto: TranslationCommentDto,
    entity: TranslationComment,
  ): TranslationComment {
    val previousText = entity.text
    entity.text = withMentionableTokensOnly(dto.text, entity.translation)
    entity.state = dto.state
    return this.update(entity).also { commentNotifier.notifyNewMentions(it, previousText) }
  }

  private fun withMentionableTokensOnly(
    text: String,
    translation: Translation,
  ): String {
    val mentionable =
      userAccountService.findMentionableIds(translation.key.project.id, CommentMentions.userIds(text))
    val filtered = CommentMentions.keepOnly(text, mentionable)
    if (filtered.isBlank()) throw BadRequestException(Message.REQUEST_VALIDATION_ERROR, listOf("text"))
    return filtered
  }

  fun findMentionedUsersByCommentId(comments: Collection<TranslationComment>): Map<Long, List<UserAccount>> =
    comments
      .filter { CommentMentions.userIds(it.text).isNotEmpty() }
      .groupBy { it.translation.key.project.id }
      .flatMap { (projectId, projectComments) -> findMentionedUsersByCommentId(projectId, projectComments) }
      .toMap()

  private fun findMentionedUsersByCommentId(
    projectId: Long,
    comments: List<TranslationComment>,
  ): List<Pair<Long, List<UserAccount>>> {
    val ids = comments.flatMap { CommentMentions.userIds(it.text) }.toSet()
    val users = userAccountService.findMentionableUsers(projectId, ids)
    return comments.map { comment -> comment.id to CommentMentions.userIds(comment.text).mapNotNull { users[it] } }
  }

  @Transactional
  fun setState(
    entity: TranslationComment,
    state: TranslationCommentState,
  ): TranslationComment {
    entity.state = state
    return this.update(entity)
  }

  fun getPaged(
    translation: Translation,
    pageable: Pageable,
  ): Page<TranslationComment> {
    return translationCommentRepository.getPagedByTranslation(translation, pageable)
  }

  @Transactional
  fun delete(entity: TranslationComment) {
    deleteByIds(listOf(entity.id))
  }

  @Transactional
  fun deleteByIds(ids: List<Long>) {
    return translationCommentRepository.deleteAllByIdIn(ids)
  }

  fun create(entity: TranslationComment): TranslationComment {
    return translationCommentRepository.save(entity)
  }

  fun saveAll(entities: Collection<TranslationComment>) {
    translationCommentRepository.saveAll(entities)
  }

  fun update(entity: TranslationComment): TranslationComment = translationCommentRepository.save(entity)

  fun deleteByTranslationIdIn(ids: Collection<Long>) {
    return translationCommentRepository.deleteByTranslationIdIn(ids)
  }

  fun deleteAllByProject(projectId: Long) {
    entityManager
      .createNativeQuery(
        "DELETE FROM translation_comment WHERE translation_id IN " +
          "(SELECT id FROM translation WHERE key_id IN " +
          "(SELECT id FROM key WHERE project_id = :projectId))",
      ).setParameter("projectId", projectId)
      .executeUpdate()
  }
}
