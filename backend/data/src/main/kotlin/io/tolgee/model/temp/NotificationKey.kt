package io.tolgee.model.temp

import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table

/**
 * The keys of a work notification, for the `filterNotification` translations filter.
 * `TranslationViewDataProvider` creates this temporary table per request; there is no migration for it.
 */
@Table(name = "temp_notification_keys")
@Entity
class NotificationKey {
  @Id
  val keyId: Long = 0
}
