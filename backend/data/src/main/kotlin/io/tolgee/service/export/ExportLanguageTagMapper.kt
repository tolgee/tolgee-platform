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
  private val languageMappings: Map<String, String>?,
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
        localeTag = view.localeTag,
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
    languageMappings?.forEach { (from, to) ->
      if (to.isBlank()) {
        throw BadRequestException(Message.INVALID_EXPORT_LANGUAGE_MAPPINGS, listOf(from, to))
      }
    }

    if (isEmpty) {
      return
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

  /**
   * Different tags can still end up in the same file once they're converted for the path
   * (`en-US` and `en_US` both become `values-en-rUS` or `en_US`). Rejects that when a mapping
   * caused it. Languages that share a file without mappings (formats with all languages in
   * one file) are left alone. Paths are checked with each language's actual namespaces, so
   * languages exported into different namespace folders don't collide.
   *
   * @param exportedFiles the namespace and project tag of each exported translation
   * @param getFilePath returns the file path the format would use for the given namespace and tag
   */
  fun validateFilePaths(
    exportedFiles: Collection<Pair<String?, String>>,
    getFilePath: (namespace: String?, languageTag: String) -> String,
  ) {
    if (isEmpty) {
      return
    }

    exportedFiles
      .distinct()
      .groupBy { (namespace, tag) -> getFilePath(namespace, map(tag)) }
      .forEach { (path, files) ->
        val collidingFiles = files.distinctBy { (namespace, tag) -> getFilePath(namespace, tag) }
        if (collidingFiles.size > 1) {
          val collidingTags = collidingFiles.map { it.second }.distinct()
          throw BadRequestException(Message.INVALID_EXPORT_LANGUAGE_MAPPINGS, collidingTags + path)
        }
      }
  }
}
