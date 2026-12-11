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
    trigger.skippedAt.set(preferences, currentDateProvider.date)
    trigger.skipCount.set(preferences, trigger.skipCount.get(preferences) + 1)
    userPreferencesService.save(preferences)
  }

  fun findDuePrompts(user: UserAccountView): Set<PasskeyPromptTrigger> {
    if (!PasskeyService.canManagePasskeys(user.accountType, user.hasPassword)) return emptySet()
    if (user.hasPasskeys) return emptySet()
    val createdAt = user.createdAt ?: return emptySet()
    val now = currentDateProvider.date.toInstant()
    if (createdAt.toInstant() + PROMPT_MIN_ACCOUNT_AGE > now) return emptySet()
    val preferences =
      userPreferencesRepository.findById(user.id).orElse(null) ?: return PasskeyPromptTrigger.entries.toSet()
    return PasskeyPromptTrigger.entries
      .filter { trigger ->
        val skippedAt = trigger.skippedAt.get(preferences) ?: return@filter true
        val skipIndex = (trigger.skipCount.get(preferences) - 1).coerceIn(PROMPT_SKIP_DURATIONS.indices)
        skippedAt.toInstant() + PROMPT_SKIP_DURATIONS[skipIndex] <= now
      }.toSet()
  }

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
    val PROMPT_SKIP_DURATIONS: List<Duration> = listOf(Duration.ofDays(3), Duration.ofDays(14), Duration.ofDays(90))
  }
}
