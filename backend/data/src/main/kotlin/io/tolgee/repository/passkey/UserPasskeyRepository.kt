package io.tolgee.repository.passkey

import io.tolgee.model.passkey.UserPasskey
import jakarta.persistence.LockModeType
import org.springframework.context.annotation.Lazy
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Lock
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import org.springframework.stereotype.Repository

@Repository
@Lazy
interface UserPasskeyRepository : JpaRepository<UserPasskey, Long> {
  @Query("from UserPasskey p where p.userAccount.id = :userAccountId order by p.id")
  fun findAllByUserAccountId(userAccountId: Long): List<UserPasskey>

  @Query("from UserPasskey p where p.id = :id and p.userAccount.id = :userAccountId")
  fun findByIdAndUserAccountId(
    id: Long,
    userAccountId: Long,
  ): UserPasskey?

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("from UserPasskey p where p.id = :id and p.userAccount.id = :userAccountId")
  fun findAndLockByIdAndUserAccountId(
    id: Long,
    userAccountId: Long,
  ): UserPasskey?

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("from UserPasskey p where p.credentialId = :credentialId and p.userAccount.id = :userAccountId")
  fun findAndLockByCredentialIdAndUserAccountId(
    credentialId: ByteArray,
    userAccountId: Long,
  ): UserPasskey?

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query(
    """
    from UserPasskey p
    where p.credentialId = :credentialId
      and exists (select 1 from UserAccount ua where ua = p.userAccount and ua.deletedAt is null)
    """,
  )
  fun findAndLockByCredentialIdOfActiveUser(credentialId: ByteArray): UserPasskey?

  @Query("select count(p) > 0 from UserPasskey p where p.credentialId = :credentialId")
  fun existsByCredentialId(credentialId: ByteArray): Boolean

  @Query("select count(p) > 0 from UserPasskey p where p.userAccount.id = :userAccountId")
  fun existsByUserAccountId(userAccountId: Long): Boolean

  @Query("select count(p) from UserPasskey p where p.userAccount.id = :userAccountId")
  fun countByUserAccountId(userAccountId: Long): Long

  @Modifying
  @Query("delete from UserPasskey p where p.userAccount.id = :userAccountId")
  fun deleteAllByUserAccountId(userAccountId: Long)
}
