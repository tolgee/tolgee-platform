package io.tolgee.ee.component.gitIntegration

import io.tolgee.formats.ExportFormat
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

class GitEditedInGitTest {
  private val left = mapOf("hello" to "Hello", "bye" to "Bye", "mine" to "Mine")
  private val exported = mapOf("hello" to "Hello!", "bye" to "Bye", "fresh" to "Fresh")

  @Test
  fun `a file nobody touched was not edited`() {
    assertEdited(left, false)
  }

  @Test
  fun `a key added in Git is not an edit`() {
    assertEdited(left + ("added" to "Added"), false)
  }

  @Test
  fun `a changed value of a key Tolgee pushes is an edit`() {
    assertEdited(left + ("bye" to "Goodbye"), true)
  }

  @Test
  fun `a deleted key that Tolgee pushes is an edit`() {
    assertEdited(left - "bye", true)
  }

  @Test
  fun `a changed value of a key Tolgee does not push is not an edit`() {
    assertEdited(left + ("mine" to "Ours"), false)
  }

  @Test
  fun `a changed spacing inside an Apple strings value is an edit, around it is not`() {
    val format = AppleStringsGitFileFormat
    val synced = "\"hello\" = \"a b\";\n"
    val exported = "\"hello\" = \"a b\";\n"

    assertThat(format.wasEditedInGit(synced, "\"hello\" = \"a  b\";\n", exported)).isTrue()
    assertThat(format.wasEditedInGit(synced, "\"hello\"=\"a b\";\n", exported)).isFalse()
  }

  @Test
  fun `a changed spacing inside an Android value is an edit, a new line between tags is not`() {
    val format = GitFileFormats.of(ExportFormat.ANDROID_XML)
    val synced = "<resources>\n  <string name=\"hello\">\"a b\"</string>\n</resources>\n"

    assertThat(format.wasEditedInGit(synced, synced.replace("a b", "a  b"), synced)).isTrue()
    assertThat(format.wasEditedInGit(synced, synced.replace("\n  <string", "\n\n    <string"), synced)).isFalse()
  }

  @Test
  fun `a text that became nested texts in Git is an edit`() {
    val format = GitFileFormats.of(ExportFormat.JSON)
    val synced = """{"a":"old"}"""
    val exported = """{"a":{"b":"from Tolgee"}}"""

    assertThat(format.wasEditedInGit(synced, """{"a":{"b":"from Git"}}""", exported)).isTrue()
    assertThat(format.wasEditedInGit(synced, synced, exported)).isFalse()
  }

  @Test
  fun `a deleted file without a key Tolgee pushes is not an edit`() {
    kinds.forEach { kind ->
      assertThat(kind.format.wasEditedInGit(kind.write(mapOf("mine" to "Mine")), null, kind.write(exported)))
        .describedAs(kind.name)
        .isFalse()
    }
  }

  @Test
  fun `a deleted file is an edit`() {
    kinds.forEach { kind ->
      assertThat(kind.format.wasEditedInGit(kind.write(left), null, kind.write(exported)))
        .describedAs(kind.name)
        .isTrue()
    }
  }

  @Test
  fun `a file that cannot be read at the synced commit is nothing to compare with`() {
    kinds.forEach { kind ->
      assertThat(kind.format.wasEditedInGit("<<< not a file of the format", kind.write(left), kind.write(exported)))
        .describedAs(kind.name)
        .isFalse()
    }
  }

  private fun assertEdited(
    current: Map<String, String>,
    expected: Boolean,
  ) {
    kinds.forEach { kind ->
      assertThat(kind.format.wasEditedInGit(kind.write(left), kind.write(current), kind.write(exported)))
        .describedAs(kind.name)
        .isEqualTo(expected)
    }
  }

  private class Kind(
    val name: String,
    val format: GitFileFormatInterface,
    val write: (Map<String, String>) -> String,
  )

  private val kinds =
    listOf(
      Kind("JSON", GitFileFormats.of(ExportFormat.JSON), ::json),
      Kind("Flutter ARB", GitFileFormats.of(ExportFormat.FLUTTER_ARB)) { json(mapOf("@@locale" to "en") + it) },
      Kind("Android XML", GitFileFormats.of(ExportFormat.ANDROID_XML), ::androidXml),
      Kind("Apple strings", GitFileFormats.of(ExportFormat.APPLE_STRINGS_STRINGSDICT), ::appleStrings),
      Kind("String Catalog", GitFileFormats.of(ExportFormat.APPLE_XCSTRINGS), ::stringCatalog),
    )

  private fun json(entries: Map<String, String>): String {
    return entries.entries.joinToString(",\n", "{\n", "\n}\n") { (key, value) -> "  \"$key\": \"$value\"" }
  }

  private fun androidXml(entries: Map<String, String>): String {
    val lines = entries.entries.joinToString("\n") { (key, value) -> "  <string name=\"$key\">$value</string>" }
    return "<resources>\n$lines\n</resources>\n"
  }

  private fun appleStrings(entries: Map<String, String>): String {
    return entries.entries.joinToString("") { (key, value) -> "\"$key\" = \"$value\";\n" }
  }

  private fun stringCatalog(entries: Map<String, String>): String {
    val strings =
      entries.entries.joinToString(",") { (key, value) ->
        """"$key":{"localizations":{"en":{"stringUnit":{"state":"translated","value":"$value"}}}}"""
      }
    return """{"sourceLanguage":"en","strings":{$strings},"version":"1.0"}"""
  }
}
