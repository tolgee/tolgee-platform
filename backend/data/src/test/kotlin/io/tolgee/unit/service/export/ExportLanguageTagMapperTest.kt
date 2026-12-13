package io.tolgee.unit.service.export

import io.tolgee.constants.Message
import io.tolgee.dtos.cacheable.LanguageDto
import io.tolgee.dtos.request.export.ExportParams
import io.tolgee.exceptions.BadRequestException
import io.tolgee.formats.ExportFormat
import io.tolgee.formats.csv.out.CsvFileExporter
import io.tolgee.service.export.ExportFilePathProvider
import io.tolgee.service.export.ExportFileStructureTemplateProvider
import io.tolgee.service.export.ExportLanguageTagMapper
import io.tolgee.testing.assert
import io.tolgee.unit.util.getExported
import io.tolgee.util.buildExportTranslationList
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.Test

class ExportLanguageTagMapperTest {
  private val mapper = ExportLanguageTagMapper(mapOf("en" to "en_US", "cs" to "cs_CZ"))

  @Test
  fun `maps translation views and keeps unmapped tags`() {
    val translations =
      buildExportTranslationList {
        add(languageTag = "en", keyName = "key", text = "Hello")
        add(languageTag = "de", keyName = "key", text = "Hallo")
      }.translations

    mapper
      .map(translations)
      .map { it.languageTag to it.text }
      .assert
      .containsExactly("en_US" to "Hello", "de" to "Hallo")
  }

  @Test
  fun `maps base language without modifying the original`() {
    val original = LanguageDto(id = 1, tag = "en", base = true)

    mapper.map(original).tag.assert.isEqualTo("en_US")
    original.tag.assert.isEqualTo("en")
  }

  @Test
  fun `maps requested languages without modifying original params`() {
    val params = ExportParams(languages = setOf("en", "de"), format = ExportFormat.CSV)

    mapper
      .map(params)
      .languages
      .assert
      .containsExactlyInAnyOrder("en_US", "de")
    params.languages.assert.containsExactlyInAnyOrder("en", "de")
  }

  @Test
  fun `CSV columns use mapped tags when languages are requested`() {
    val params = mapper.map(ExportParams(languages = setOf("en", "cs"), format = ExportFormat.CSV))
    val translations =
      mapper.map(
        buildExportTranslationList {
          add(languageTag = "en", keyName = "key", text = "Hello")
          add(languageTag = "cs", keyName = "key", text = "Ahoj")
        }.translations,
      )
    val exporter =
      CsvFileExporter(
        translations,
        params,
        false,
        ExportFilePathProvider(
          ExportFileStructureTemplateProvider(params, translations).validateAndGetTemplate(),
          "csv",
        ),
      )

    getExported(exporter)["all.csv"]!!
      .lines()
      .take(2)
      .assert
      .containsExactly("\"key\",\"cs_CZ\",\"en_US\"", "\"key\",\"Ahoj\",\"Hello\"")
  }

  @Test
  fun `throws when two exported languages map to the same tag`() {
    assertThatThrownBy {
      ExportLanguageTagMapper(mapOf("en" to "de")).validate(listOf("en", "de"))
    }.isInstanceOf(BadRequestException::class.java)
      .extracting("tolgeeMessage")
      .isEqualTo(Message.INVALID_EXPORT_LANGUAGE_MAPPINGS)
  }

  @Test
  fun `throws when mapped tag is blank`() {
    assertThatThrownBy {
      ExportLanguageTagMapper(mapOf("en" to "")).validate(listOf("en"))
    }.isInstanceOf(BadRequestException::class.java)
  }

  @Test
  fun `does not throw when mapping collides only with language not exported`() {
    ExportLanguageTagMapper(mapOf("en" to "de")).validate(listOf("en"))
  }
}
