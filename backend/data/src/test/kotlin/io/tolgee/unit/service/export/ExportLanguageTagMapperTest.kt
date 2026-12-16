package io.tolgee.unit.service.export

import io.tolgee.constants.Message
import io.tolgee.dtos.cacheable.LanguageDto
import io.tolgee.dtos.request.export.ExportParams
import io.tolgee.exceptions.BadRequestException
import io.tolgee.formats.ExportFormat
import io.tolgee.formats.csv.out.CsvFileExporter
import io.tolgee.formats.po.out.PoFileExporter
import io.tolgee.formats.xmlResources.out.XmlResourcesExporter
import io.tolgee.model.ILanguage
import io.tolgee.service.export.ExportFilePathProvider
import io.tolgee.service.export.ExportFileStructureTemplateProvider
import io.tolgee.service.export.ExportLanguageTagMapper
import io.tolgee.testing.assert
import io.tolgee.unit.util.getExported
import io.tolgee.util.buildExportTranslationList
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.Test
import org.mockito.Mockito.mock
import org.mockito.kotlin.whenever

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

    mapper
      .map(original)
      .tag.assert
      .isEqualTo("en_US")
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

  @Test
  fun `throws when blank tag is mapped to itself`() {
    assertThatThrownBy {
      ExportLanguageTagMapper(mapOf("" to "")).validate(listOf("en"))
    }.isInstanceOf(BadRequestException::class.java)
      .extracting("tolgeeMessage")
      .isEqualTo(Message.INVALID_EXPORT_LANGUAGE_MAPPINGS)
  }

  @Test
  fun `keeps mapping to the same tag as no-op`() {
    val identity = ExportLanguageTagMapper(mapOf("en" to "en"))
    identity.validate(listOf("en", "de"))
    identity.isEmpty.assert.isTrue()
  }

  @Test
  fun `keeps project tag as locale tag`() {
    val translations =
      buildExportTranslationList {
        add(languageTag = "en", keyName = "key", text = "Hello")
      }.translations

    val mapped = mapper.map(translations).single()
    mapped.languageTag.assert.isEqualTo("en_US")
    mapped.localeTag.assert.isEqualTo("en")
  }

  @Test
  fun `throws when mapped tags end up in the same file after path conversion`() {
    val pathProvider = ExportFilePathProvider("{snakeLanguageTag}.{extension}", "json")

    assertThatThrownBy {
      ExportLanguageTagMapper(mapOf("en" to "en-US", "de" to "en_US"))
        .validateFilePaths(listOf(null to "en", null to "de"), pathProvider::getFilePath)
    }.isInstanceOf(BadRequestException::class.java)
      .extracting("tolgeeMessage")
      .isEqualTo(Message.INVALID_EXPORT_LANGUAGE_MAPPINGS)
  }

  @Test
  fun `throws when mapped tags end up in the same android resource folder`() {
    val pathProvider = ExportFilePathProvider("values-{androidLanguageTag}/strings.{extension}", "xml")

    assertThatThrownBy {
      ExportLanguageTagMapper(mapOf("en" to "en-US", "de" to "en_US"))
        .validateFilePaths(listOf(null to "en", null to "de"), pathProvider::getFilePath)
    }.isInstanceOf(BadRequestException::class.java)
  }

  @Test
  fun `does not throw when mapped tags end up in different namespace folders`() {
    val pathProvider = ExportFilePathProvider("{namespace}/{snakeLanguageTag}.{extension}", "json")

    ExportLanguageTagMapper(mapOf("en" to "en-US", "de" to "en_US"))
      .validateFilePaths(listOf("A" to "en", "B" to "de"), pathProvider::getFilePath)
  }

  @Test
  fun `throws when mapped tags end up in the same file of one namespace`() {
    val pathProvider = ExportFilePathProvider("{namespace}/{snakeLanguageTag}.{extension}", "json")

    assertThatThrownBy {
      ExportLanguageTagMapper(mapOf("en" to "en-US", "de" to "en_US"))
        .validateFilePaths(listOf("A" to "en", "B" to "de", "B" to "en"), pathProvider::getFilePath)
    }.isInstanceOf(BadRequestException::class.java)
      .extracting("tolgeeMessage")
      .isEqualTo(Message.INVALID_EXPORT_LANGUAGE_MAPPINGS)
  }

  @Test
  fun `does not throw for languages that share a file without mappings`() {
    val pathProvider = ExportFilePathProvider("all.{extension}", "csv")

    ExportLanguageTagMapper(mapOf("en" to "en_US"))
      .validateFilePaths(listOf(null to "en", null to "de"), pathProvider::getFilePath)
  }

  @Test
  fun `PO uses plural rules of the project language`() {
    val ja = ExportLanguageTagMapper(mapOf("ja" to "jp"))
    val params = ja.map(ExportParams(format = ExportFormat.PO))
    val translations =
      ja.map(
        buildExportTranslationList {
          add(languageTag = "ja", keyName = "key", text = "{count, plural, other {# 日}}") {
            key.isPlural = true
          }
        }.translations,
      )
    val baseLanguage = mock<ILanguage>()
    whenever(baseLanguage.tag).thenAnswer { "en" }
    val exporter =
      PoFileExporter(
        translations = translations,
        exportParams = params,
        baseLanguage = baseLanguage,
        projectIcuPlaceholdersSupport = true,
        filePathProvider =
          ExportFilePathProvider(
            ExportFileStructureTemplateProvider(params, translations).validateAndGetTemplate(),
            "po",
          ),
      )

    val po = getExported(exporter)["jp.po"]!!
    po.assert.contains("Language: jp")
    po.assert.contains("Plural-Forms: nplurals=1; plural=0")
  }

  @Test
  fun `Android plurals keep forms of the project language`() {
    val ru = ExportLanguageTagMapper(mapOf("ru" to "en"))
    val params = ru.map(ExportParams(format = ExportFormat.ANDROID_XML))
    val translations =
      ru.map(
        buildExportTranslationList {
          add(
            languageTag = "ru",
            keyName = "key",
            text = "{count, plural, one {# день} few {# дня} many {# дней} other {# дня}}",
          ) {
            key.isPlural = true
          }
        }.translations,
      )
    val exporter =
      XmlResourcesExporter(
        translations = translations,
        exportParams = params,
        isProjectIcuPlaceholdersEnabled = true,
        filePathProvider =
          ExportFilePathProvider(
            ExportFileStructureTemplateProvider(params, translations).validateAndGetTemplate(),
            "xml",
          ),
      )

    val xml = getExported(exporter)["values-en/strings.xml"]!!
    xml.assert.contains("<item quantity=\"few\">")
    xml.assert.contains("<item quantity=\"many\">")
  }

  @Test
  fun `PO header escapes mapped tag`() {
    val mapper = ExportLanguageTagMapper(mapOf("en" to "en\"US"))
    val params = mapper.map(ExportParams(format = ExportFormat.PO))
    val translations =
      mapper.map(
        buildExportTranslationList {
          add(languageTag = "en", keyName = "key", text = "Hello")
        }.translations,
      )
    val baseLanguage = mock<ILanguage>()
    whenever(baseLanguage.tag).thenAnswer { "en" }
    val exporter =
      PoFileExporter(
        translations = translations,
        exportParams = params,
        baseLanguage = baseLanguage,
        projectIcuPlaceholdersSupport = true,
        filePathProvider = ExportFilePathProvider("{languageTag}.{extension}", "po"),
      )

    val po = getExported(exporter).values.single()
    po.assert.contains("\"Language: en\\\"US\\n\"")
  }
}
