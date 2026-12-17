package io.tolgee.repository.assistant

import io.tolgee.dtos.AssistantConversationListItem
import io.tolgee.model.assistant.AssistantConversation
import org.springframework.context.annotation.Lazy
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.stereotype.Repository

@Repository
@Lazy
interface AssistantConversationRepository : JpaRepository<AssistantConversation, Long> {
  @Query(
    """
    select new io.tolgee.dtos.AssistantConversationListItem(c.id, c.title, p.id, c.updatedAt)
    from AssistantConversation c
    left join c.project p
    where c.userAccount.id = :userId and c.organization.id = :organizationId
    order by c.updatedAt desc
    """,
    countQuery = """
    select count(c) from AssistantConversation c
    where c.userAccount.id = :userId and c.organization.id = :organizationId
    """,
  )
  fun findListItems(
    userId: Long,
    organizationId: Long,
    pageable: Pageable,
  ): Page<AssistantConversationListItem>

  fun findByIdAndUserAccountIdAndOrganizationId(
    id: Long,
    userId: Long,
    organizationId: Long,
  ): AssistantConversation?
}
