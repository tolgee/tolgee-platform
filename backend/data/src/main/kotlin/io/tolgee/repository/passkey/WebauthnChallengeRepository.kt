package io.tolgee.repository.passkey

import io.tolgee.model.passkey.WebauthnChallenge
import io.tolgee.model.passkey.WebauthnChallengeType
import org.springframework.context.annotation.Lazy
import org.springframework.data.domain.Limit
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import org.springframework.stereotype.Repository
import java.util.Date

@Repository
@Lazy
interface WebauthnChallengeRepository : JpaRepository<WebauthnChallenge, String> {
  @Query(
    """
    from WebauthnChallenge c
    where c.id = :id and c.userAccount.id = :userAccountId and c.type = :type
    """,
  )
  fun findForUser(
    id: String,
    userAccountId: Long,
    type: WebauthnChallengeType,
  ): WebauthnChallenge?

  @Query(
    """
    from WebauthnChallenge c
    where c.id = :id and c.userAccount is null and c.type = :type
    """,
  )
  fun findUnbound(
    id: String,
    type: WebauthnChallengeType,
  ): WebauthnChallenge?

  @Query(
    """
    from WebauthnChallenge c
    where c.userAccount.id = :userAccountId and c.type = :type
    order by c.expiresAt, c.createdAt
    """,
  )
  fun findAllForUserOldestFirst(
    userAccountId: Long,
    type: WebauthnChallengeType,
  ): List<WebauthnChallenge>

  @Query("select count(c) from WebauthnChallenge c where c.userAccount is null and c.type = :type")
  fun countUnbound(type: WebauthnChallengeType): Long

  @Query(
    """
    select c.id from WebauthnChallenge c
    where c.userAccount is null and c.type = :type
    order by c.expiresAt, c.createdAt
    """,
  )
  fun findUnboundIdsOldestFirst(
    type: WebauthnChallengeType,
    limit: Limit,
  ): List<String>

  @Modifying
  @Query("delete from WebauthnChallenge c where c.id = :id")
  fun deleteByIdReturningCount(id: String): Int

  @Modifying
  @Query("delete from WebauthnChallenge c where c.expiresAt < :now")
  fun deleteExpired(now: Date): Int

  @Modifying
  @Query("delete from WebauthnChallenge c where c.userAccount.id = :userAccountId")
  fun deleteAllByUserAccountId(userAccountId: Long)
}
