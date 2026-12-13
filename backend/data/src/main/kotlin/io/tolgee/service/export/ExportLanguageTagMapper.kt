package io.tolgee.service.export

import io.tolgee.constants.Message
import io.tolgee.dtos.IExportParams
import io.tolgee.dtos.cacheable.LanguageDto
import io.tolgee.dtos.request.export.ExportParams
import io.tolgee.exceptions.BadRequestException
import io.tolgee.service.export.dataProvider.ExportTranslationView

/**
 * Remaps project language tags to the tags requested by the client, so exported files
 * (file names and content) contain the requested tags instead of the stored ones.
 *
 * Languages without mapping keep their project tag.
 */
class ExportLanguageTagMapper(
  languageMappings: Map<String, String>?,
) {
  private val mappings: Map<String, String> = languageMappings?.filter { it.key != it.value } ?: emptyMap()

  val isEmpty: Boolean
    get() = mappings.isEmpty()

  fun map(tag: String): String = mappings[tag] ?: tag

  fun map(translations: List<ExportTranslationView>): List<ExportTranslationView> {
    if (isEmpty) {
      return translations
    }
    return translations.map { view ->
      ExportTranslationView(
        id = view.id,
        text = view.text,
        state = view.state,
        key = view.key,
        languageTag = map(view.languageTag),
        description = view.description,
      )
    }
  }

  fun map(language: LanguageDto): LanguageDto {
    if (isEmpty) {
      return language
    }
    return language.copy(tag = map(language.tag))
  }

  /**
   * Returns params to be passed to exporters, with the `languages` remapped.
   * The original params are not modified, since they may be backed by a managed entity.
   */
  fun map(exportParams: IExportParams): IExportParams {
    if (isEmpty) {
      return exportParams
    }
    return ExportParams().also {
      it.copyPropsFrom(exportParams)
      it.languages = exportParams.languages?.map { tag -> map(tag) }?.toSet()
    }
  }

  /**
   * Validates that no target tag is blank and that no two exported languages
   * end up with the same tag, since their files would overwrite each other.
   */
  fun validate(exportedTags: Collection<String>) {
    if (isEmpty) {
      return
    }

    mappings.forEach { (from, to) ->
      if (to.isBlank()) {
        throw BadRequestException(Message.INVALID_EXPORT_LANGUAGE_MAPPINGS, listOf(from, to))
      }
    }

    exportedTags
      .distinct()
      .groupBy { map(it) }
      .forEach { (to, fromTags) ->
        if (fromTags.size > 1) {
          throw BadRequestException(Message.INVALID_EXPORT_LANGUAGE_MAPPINGS, fromTags + to)
        }
      }
  }
}
