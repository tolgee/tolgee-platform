package io.tolgee.api.v2.controllers.v2ExportController

import io.tolgee.ProjectAuthControllerTest
import io.tolgee.constants.Message
import io.tolgee.development.testDataBuilder.data.TranslationsTestData
import io.tolgee.fixtures.andHasErrorMessage
import io.tolgee.fixtures.andIsBadRequest
import io.tolgee.fixtures.andIsOk
import io.tolgee.testing.annotations.ProjectJWTAuthTestMethod
import io.tolgee.testing.assert
import net.javacrumbs.jsonunit.assertj.assertThatJson
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.test.web.servlet.MvcResult
import java.io.ByteArrayInputStream
import java.util.zip.ZipInputStream

class V2ExportControllerLanguageMappingsTest : ProjectAuthControllerTest("/v2/projects/") {
  lateinit var testData: TranslationsTestData

  @BeforeEach
  fun setup() {
    testData = TranslationsTestData()
    testDataService.saveTestData(testData.root)
    projectSupplier = { testData.project }
    userAccount = testData.user
  }

  @AfterEach
  fun cleanup() {
    testDataService.cleanTestData(testData.root)
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `GET export writes mapped language tags and keeps unmapped ones`() {
    val parsed = performExportGet("languageMappings[en]=en_US")

    parsed.keys.assert.containsExactlyInAnyOrder("en_US.json", "de.json")
    assertThatJson(parsed["en_US.json"]!!) {
      node("Z key").isEqualTo("A translation")
    }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `POST export writes mapped language tags and keeps project tags unchanged`() {
    val parsed =
      performExportPost(
        mapOf(
          "format" to "JSON",
          "languageMappings" to mapOf("en" to "en_US", "de" to "de_DE"),
        ),
      )

    parsed.keys.assert.containsExactlyInAnyOrder("en_US.json", "de_DE.json")
    assertThatJson(parsed["de_DE.json"]!!) {
      node("A key").isEqualTo("Z translation")
    }
    languageService
      .findAll(testData.project.id)
      .map { it.tag }
      .assert
      .containsExactlyInAnyOrder("en", "de")
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `mapped tags are used in file structure template placeholders`() {
    val parsed =
      performExportPost(
        mapOf(
          "format" to "JSON",
          "languages" to listOf("en"),
          "fileStructureTemplate" to "{snakeLanguageTag}/{languageTag}.{extension}",
          "languageMappings" to mapOf("en" to "en-GB"),
        ),
      )

    parsed.keys.assert.containsExactly("en_GB/en-GB.json")
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `mapped tags are written into XLIFF source and target languages`() {
    val parsed =
      performExportPost(
        mapOf(
          "format" to "XLIFF",
          "languageMappings" to mapOf("en" to "en_US", "de" to "de_DE"),
        ),
      )

    parsed.keys.assert.containsExactlyInAnyOrder("en_US.xliff", "de_DE.xliff")
    parsed["de_DE.xliff"]!!.assert.contains("source-language=\"en_US\"")
    parsed["de_DE.xliff"]!!.assert.contains("target-language=\"de_DE\"")
    parsed["de_DE.xliff"]!!.assert.doesNotContain("\"en\"")
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `mapped tags are written into PO header`() {
    val parsed =
      performExportPost(
        mapOf(
          "format" to "PO",
          "languages" to listOf("de"),
          "languageMappings" to mapOf("de" to "de_DE"),
        ),
      )

    parsed.keys.assert.containsExactly("de_DE.po")
    parsed["de_DE.po"]!!.assert.contains("Language: de_DE")
    parsed["de_DE.po"]!!.assert.contains("Plural-Forms: nplurals=2; plural=(n != 1)")
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `underscore mapped tags are converted to android resource qualifiers`() {
    val parsed =
      performExportPost(
        mapOf(
          "format" to "ANDROID_XML",
          "languageMappings" to mapOf("en" to "en_US", "de" to "de_DE"),
        ),
      )

    parsed.keys.assert.containsExactlyInAnyOrder("values-en-rUS/strings.xml", "values-de-rDE/strings.xml")
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `returns 400 when mapped tag collides with requested language without exported data`() {
    performProjectAuthPost(
      "export",
      mapOf(
        "format" to "CSV",
        "languages" to listOf("en", "de"),
        "filterState" to listOf("REVIEWED"),
        "languageMappings" to mapOf("de" to "en"),
      ),
    ).andIsBadRequest
      .andHasErrorMessage(Message.INVALID_EXPORT_LANGUAGE_MAPPINGS)
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `mapped tags are used as CSV columns when languages are requested`() {
    val parsed =
      performExportPost(
        mapOf(
          "format" to "CSV",
          "languages" to listOf("en", "de"),
          "languageMappings" to mapOf("en" to "en_US", "de" to "de_DE"),
        ),
      )

    val csv = parsed["all.csv"]!!
    csv
      .lines()
      .first()
      .assert
      .isEqualTo("\"key\",\"de_DE\",\"en_US\"")
    csv.assert.contains("\"A key\",\"Z translation\"")
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `returns 400 when two exported languages are mapped to the same tag`() {
    performProjectAuthPost(
      "export",
      mapOf("languageMappings" to mapOf("de" to "en")),
    ).andIsBadRequest
      .andHasErrorMessage(Message.INVALID_EXPORT_LANGUAGE_MAPPINGS)
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `returns 400 when language is mapped to blank tag`() {
    performProjectAuthPost(
      "export",
      mapOf("languageMappings" to mapOf("de" to " ")),
    ).andIsBadRequest
      .andHasErrorMessage(Message.INVALID_EXPORT_LANGUAGE_MAPPINGS)
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `returns 400 when language is mapped to null`() {
    performProjectAuthPost(
      "export",
      mapOf("languageMappings" to mapOf("de" to null)),
    ).andIsBadRequest
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `returns 400 when mapped tags end up in the same file`() {
    performProjectAuthPost(
      "export",
      mapOf(
        "format" to "JSON",
        "fileStructureTemplate" to "{snakeLanguageTag}.{extension}",
        "languageMappings" to mapOf("en" to "en-US", "de" to "en_US"),
      ),
    ).andIsBadRequest
      .andHasErrorMessage(Message.INVALID_EXPORT_LANGUAGE_MAPPINGS)
  }

  private fun performExportGet(query: String): Map<String, String> {
    val mvcResult =
      performProjectAuthGet("export?$query")
        .andIsOk
        .andDo { obj: MvcResult -> obj.asyncResult }
        .andReturn()
    return parseZip(mvcResult.response.contentAsByteArray)
  }

  private fun performExportPost(body: Any): Map<String, String> {
    val mvcResult =
      performProjectAuthPost("export", body)
        .andIsOk
        .andDo { obj: MvcResult -> obj.asyncResult }
        .andReturn()
    return parseZip(mvcResult.response.contentAsByteArray)
  }

  private fun parseZip(responseContent: ByteArray): Map<String, String> {
    val byteArrayInputStream = ByteArrayInputStream(responseContent)
    val zipInputStream = ZipInputStream(byteArrayInputStream)

    return zipInputStream.use {
      generateSequence {
        it.nextEntry
      }.filterNot { it.isDirectory }
        .map { it.name to zipInputStream.bufferedReader().readText() }
        .toMap()
    }
  }
}
