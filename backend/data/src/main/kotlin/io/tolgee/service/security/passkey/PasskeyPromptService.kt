package io.tolgee.service.security.passkey

import io.tolgee.component.CurrentDateProvider
import io.tolgee.dtos.queryResults.UserAccountView
import io.tolgee.dtos.security.passkey.PasskeyPromptTrigger
import io.tolgee.model.UserPreferences
import io.tolgee.repository.UserPreferencesRepository
import io.tolgee.service.security.UserPreferencesService
import org.springframework.stereotype.Service
import java.time.Duration
import java.util.Date
import kotlin.reflect.KMutableProperty1

@Service
class PasskeyPromptService(
  private val currentDateProvider: CurrentDateProvider,
  private val userPreferencesService: UserPreferencesService,
  private val userPreferencesRepository: UserPreferencesRepository,
) {
  fun skip(
    userId: Long,
    trigger: PasskeyPromptTrigger,
  ) {
    val preferences = userPreferencesService.findOrCreate(userId)
    if (isSkipped(trigger, preferences)) return
    trigger.skippedAt.set(preferences, currentDateProvider.date)
    trigger.skipCount.set(preferences, trigger.skipCount.get(preferences) + 1)
    userPreferencesService.save(preferences)
  }

  fun findDuePrompts(user: UserAccountView): Set<PasskeyPromptTrigger> {
    if (!PasskeyService.canManagePasskeys(user.accountType, user.hasPassword)) return emptySet()
    if (user.hasPasskeys) return emptySet()
    val createdAt = user.createdAt ?: return emptySet()
    if (createdAt.toInstant() + PROMPT_MIN_ACCOUNT_AGE > currentDateProvider.date.toInstant()) return emptySet()
    val preferences =
      userPreferencesRepository.findById(user.id).orElse(null) ?: return PasskeyPromptTrigger.entries.toSet()
    return PasskeyPromptTrigger.entries.filterNot { isSkipped(it, preferences) }.toSet()
  }

  private fun isSkipped(
    trigger: PasskeyPromptTrigger,
    preferences: UserPreferences,
  ): Boolean {
    val skippedAt = trigger.skippedAt.get(preferences) ?: return false
    val skippedUntil = skippedAt.toInstant() + skipDurationAfter(trigger.skipCount.get(preferences))
    return skippedUntil > currentDateProvider.date.toInstant()
  }

  private fun skipDurationAfter(skipCount: Int): Duration =
    PROMPT_SKIP_DURATIONS_BY_SKIP_COUNT[(skipCount - 1).coerceIn(PROMPT_SKIP_DURATIONS_BY_SKIP_COUNT.indices)]

  private val PasskeyPromptTrigger.skippedAt: KMutableProperty1<UserPreferences, Date?>
    get() =
      when (this) {
        PasskeyPromptTrigger.SIGN_IN -> UserPreferences::passkeyPromptSignInSkippedAt
        PasskeyPromptTrigger.STEP_UP -> UserPreferences::passkeyPromptStepUpSkippedAt
      }

  private val PasskeyPromptTrigger.skipCount: KMutableProperty1<UserPreferences, Int>
    get() =
      when (this) {
        PasskeyPromptTrigger.SIGN_IN -> UserPreferences::passkeyPromptSignInSkipCount
        PasskeyPromptTrigger.STEP_UP -> UserPreferences::passkeyPromptStepUpSkipCount
      }

  companion object {
    val PROMPT_MIN_ACCOUNT_AGE: Duration = Duration.ofDays(7)
    val PROMPT_SKIP_DURATIONS_BY_SKIP_COUNT: List<Duration> =
      listOf(Duration.ofDays(3), Duration.ofDays(14), Duration.ofDays(90))
  }
}
