package io.tolgee.service.export.dataProvider

import io.tolgee.model.enums.TranslationState

class ExportTranslationView(
  val id: Long?,
  val text: String?,
  val state: TranslationState = TranslationState.TRANSLATED,
  val key: ExportKeyView,
  val languageTag: String = "en",
  val description: String? = null,
  /**
   * The language tag stored in the project. It differs from [languageTag] only when the export
   * remaps tags, and it's the one to use for locale rules (e.g. plural forms).
   */
  val localeTag: String = languageTag,
)
