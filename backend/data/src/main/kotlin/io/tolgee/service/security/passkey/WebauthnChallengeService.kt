package io.tolgee.service.security.passkey

import io.tolgee.component.CurrentDateProvider
import io.tolgee.model.UserAccount
import io.tolgee.model.passkey.WebauthnChallenge
import io.tolgee.model.passkey.WebauthnChallengeType
import io.tolgee.repository.passkey.WebauthnChallengeRepository
import io.tolgee.util.addMinutes
import io.tolgee.util.executeInNewTransaction
import jakarta.persistence.EntityManager
import org.springframework.data.domain.Limit
import org.springframework.stereotype.Service
import org.springframework.transaction.PlatformTransactionManager
import org.springframework.transaction.annotation.Transactional
import java.security.SecureRandom
import java.util.UUID

@Service
class WebauthnChallengeService(
  private val challengeRepository: WebauthnChallengeRepository,
  private val currentDateProvider: CurrentDateProvider,
  private val entityManager: EntityManager,
  private val transactionManager: PlatformTransactionManager,
) {
  private val secureRandom = SecureRandom()

  @Transactional
  fun create(
    user: UserAccount?,
    type: WebauthnChallengeType,
  ): WebauthnChallenge {
    val now = currentDateProvider.date
    challengeRepository.deleteExpired(now)
    makeRoomForNewChallenge(user, type)
    val challenge =
      WebauthnChallenge().apply {
        id = UUID.randomUUID().toString()
        userAccount = user?.let { entityManager.getReference(UserAccount::class.java, it.id) }
        challenge = ByteArray(CHALLENGE_BYTES).also { secureRandom.nextBytes(it) }
        this.type = type
        expiresAt = now.addMinutes(LIFETIME_MINUTES)
      }
    return challengeRepository.save(challenge)
  }

  /**
   * Runs in its own transaction: if the caller's transaction rolled the deletion back after a failed verification,
   * the challenge would become replayable.
   */
  fun consume(
    user: UserAccount?,
    challengeId: String,
    type: WebauthnChallengeType,
  ): ByteArray? {
    return executeInNewTransaction(transactionManager) {
      val challenge = find(user, challengeId, type) ?: return@executeInNewTransaction null
      if (challengeRepository.deleteByIdReturningCount(challenge.id) != 1) {
        return@executeInNewTransaction null
      }
      if (!challenge.expiresAt.after(currentDateProvider.date)) {
        return@executeInNewTransaction null
      }
      challenge.challenge
    }
  }

  @Transactional
  fun deleteAllForUser(userAccountId: Long) {
    challengeRepository.deleteAllByUserAccountId(userAccountId)
  }

  private fun makeRoomForNewChallenge(
    user: UserAccount?,
    type: WebauthnChallengeType,
  ) {
    if (user == null) return makeRoomForNewUnboundChallenge(type)
    val live = challengeRepository.findAllForUserOldestFirst(user.id, type)
    val keep = MAX_LIVE_PER_USER_AND_TYPE - 1
    challengeRepository.deleteAllInBatch(live.dropLast(keep))
  }

  private fun makeRoomForNewUnboundChallenge(type: WebauthnChallengeType) {
    val excess = challengeRepository.countUnbound(type) - MAX_LIVE_UNBOUND_PER_TYPE + 1
    if (excess <= 0) return
    val oldest = challengeRepository.findUnboundIdsOldestFirst(type, Limit.of(excess.toInt()))
    challengeRepository.deleteAllByIdInBatch(oldest)
  }

  private fun find(
    user: UserAccount?,
    challengeId: String,
    type: WebauthnChallengeType,
  ): WebauthnChallenge? {
    if (user == null) return challengeRepository.findUnbound(challengeId, type)
    return challengeRepository.findForUser(challengeId, user.id, type)
  }

  companion object {
    const val LIFETIME_MINUTES = 5
    const val LIFETIME_MILLIS = LIFETIME_MINUTES * 60_000L
    const val MAX_LIVE_PER_USER_AND_TYPE = 5
    const val MAX_LIVE_UNBOUND_PER_TYPE = 10_000
    private const val CHALLENGE_BYTES = 32
  }
}
