package io.tolgee.service.security.passkey

import io.tolgee.component.CurrentDateProvider
import io.tolgee.dtos.queryResults.UserAccountView
import io.tolgee.dtos.security.passkey.PasskeyPromptTrigger
import io.tolgee.model.UserAccount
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
    userPreferencesService.save(preferences)
  }

  fun findDuePrompts(user: UserAccountView): Set<PasskeyPromptTrigger> {
    val canAddPasskey = user.accountType != UserAccount.AccountType.MANAGED && user.hasPassword && !user.hasPasskeys
    if (!canAddPasskey) return emptySet()
    val createdAt = user.createdAt ?: return emptySet()
    val now = currentDateProvider.date.toInstant()
    if (createdAt.toInstant() + PROMPT_MIN_ACCOUNT_AGE > now) return emptySet()
    val preferences = userPreferencesRepository.findById(user.id).orElse(null)
    return PasskeyPromptTrigger.entries
      .filter { trigger ->
        val skippedAt = preferences?.let(trigger.skippedAt::get) ?: return@filter true
        skippedAt.toInstant() + PROMPT_SKIP_DURATION <= now
      }.toSet()
  }

  private val PasskeyPromptTrigger.skippedAt: KMutableProperty1<UserPreferences, Date?>
    get() =
      when (this) {
        PasskeyPromptTrigger.SIGN_IN -> UserPreferences::passkeyPromptSignInSkippedAt
        PasskeyPromptTrigger.STEP_UP -> UserPreferences::passkeyPromptStepUpSkippedAt
      }

  companion object {
    val PROMPT_MIN_ACCOUNT_AGE: Duration = Duration.ofDays(7)
    val PROMPT_SKIP_DURATION: Duration = Duration.ofDays(90)
  }
}
