package io.tolgee.repository.passkey

import io.tolgee.model.passkey.WebauthnChallenge
import io.tolgee.model.passkey.WebauthnChallengeType
import org.springframework.context.annotation.Lazy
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
  fun find(
    id: String,
    userAccountId: Long,
    type: WebauthnChallengeType,
  ): WebauthnChallenge?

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
