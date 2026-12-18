package io.tolgee.ee.component.gitIntegration

import io.tolgee.constants.Message
import io.tolgee.formats.ExportFormat
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.Test

class GitFileFormatsTest {
  private val json = GitFileFormats.of(ExportFormat.JSON)
  private val arb = GitFileFormats.of(ExportFormat.FLUTTER_ARB)

  @Test
  fun `JSON is patched in place`() {
    val merged = json.merge("{\n    \"a\": \"A\",\n    \"mine\": \"M\"\n}\n", """{"a":"A2","c":"C"}""")

    assertThat(merged.content).isEqualTo("{\n    \"a\": \"A2\",\n    \"mine\": \"M\",\n    \"c\": \"C\"\n}\n")
    assertCounts(merged, changed = 1, added = 1)
  }

  @Test
  fun `a JSON file that is not in the repository is written as exported`() {
    val exported = "{\n  \"a\": \"A\",\n  \"b\": \"B\"\n}\n"

    val merged = json.merge(null, exported)

    assertThat(merged.content).isEqualTo(exported)
    assertCounts(merged, changed = 0, added = 2)
  }

  @Test
  fun `a repository file that is not JSON is refused with its reason`() {
    assertThatThrownBy { json.merge("not json", """{"a":"A"}""") }
      .isInstanceOfSatisfying(GitFileMergeException::class.java) {
        assertThat(it.messageCode).isEqualTo(Message.GIT_REPOSITORY_FILE_INVALID)
      }
    assertThatThrownBy { json.merge("""{"a":{"b":"B"}}""", """{"a":"A"}""") }
      .isInstanceOfSatisfying(GitFileMergeException::class.java) {
        assertThat(it.messageCode).isEqualTo(Message.GIT_REPOSITORY_FILE_CONFLICT)
      }
  }

  @Test
  fun `only i18next keeps a key by another plural form of it`() {
    val exported = """{"item_few":"F","other":"O"}"""
    val reference = """{"item_one":"1"}"""

    assertThat(GitFileFormats.of(ExportFormat.JSON_I18NEXT).keepExisting(exported, reference)).contains("item_few")
    assertThat(json.keepExisting(exported, reference)).isNull()
  }

  @Test
  fun `ARB is patched in place and keeps what it does not know`() {
    val existing =
      "{\n  \"@@locale\": \"en\",\n  \"hello\": \"Hello\",\n" +
        "  \"@hello\": {\n    \"description\": \"Greeting\"\n  },\n  \"mine\": \"Mine\"\n}\n"
    val exported = """{"@@locale":"en","hello":"Hello there","@hello":{"description":"Greeting"}}"""

    val merged = arb.merge(existing, exported)

    assertThat(merged.content).isEqualTo(existing.replace("\"Hello\"", "\"Hello there\""))
    assertCounts(merged, changed = 1, added = 0)
  }

  @Test
  fun `ARB counts texts only, not the locale and the entries with a description`() {
    val exported =
      """{"@@locale":"en","hello":"Hello","@hello":{"description":"Greeting","placeholders":{"name":{}}}}"""

    val merged = arb.merge("{\n  \"old\": \"Old\"\n}\n", exported)

    assertThat(merged.content).contains("\"@@locale\": \"en\"", "\"@hello\": {", "\"old\": \"Old\"")
    assertCounts(merged, changed = 0, added = 1)
  }

  @Test
  fun `ARB with only existing keys is left out when no text is left`() {
    val reference = """{"@@locale":"en","hello":"Hello"}"""

    assertThat(arb.keepExisting("""{"@@locale":"de","other":"Andere"}""", reference)).isNull()
    assertThat(arb.keepExisting("""{"@@locale":"de","hello":"Hallo","other":"Andere"}""", reference))
      .contains("Hallo")
      .doesNotContain("Andere")
  }

  @Test
  fun `ARB leaves a text without a translation alone`() {
    val existing = "{\n  \"hello\": \"Ahoj\"\n}\n"

    val merged = arb.merge(existing, """{"@@locale":"cs","hello":null,"bye":"Nashle"}""")

    assertThat(merged.content).contains("\"hello\": \"Ahoj\"", "\"bye\": \"Nashle\"")
    assertCounts(merged, changed = 0, added = 1)
  }

  @Test
  fun `merging its own ARB output changes nothing`() {
    val exported = """{"@@locale":"en","hello":"Hello","@hello":{"description":"Greeting"}}"""
    val first = arb.merge("{\n  \"old\": \"Old\"\n}\n", exported)

    val second = arb.merge(first.content, exported)

    assertThat(second.content).isEqualTo(first.content)
    assertCounts(second, changed = 0, added = 0)
  }

  @Test
  fun `a format that is not built yet is not supported`() {
    assertThat(GitFileFormats.isSupported(ExportFormat.FLUTTER_ARB)).isTrue()
    assertThat(GitFileFormats.isSupported(ExportFormat.ANDROID_XML)).isTrue()
    assertThat(GitFileFormats.isSupported(ExportFormat.APPLE_STRINGS_STRINGSDICT)).isTrue()
    assertThat(GitFileFormats.isSupported(ExportFormat.APPLE_XCSTRINGS)).isTrue()
    assertThat(GitFileFormats.byExtension("App/Localizable.xcstrings")).isEqualTo(ExportFormat.APPLE_XCSTRINGS)
    assertThat(GitFileFormats.isSupported(ExportFormat.PO)).isFalse()
    assertThat(GitFileFormats.byExtension("en.lproj/Localizable.stringsdict"))
      .isEqualTo(ExportFormat.APPLE_STRINGS_STRINGSDICT)
    assertThat(GitFileFormats.extensionOf(ExportFormat.APPLE_STRINGS_STRINGSDICT)).isEqualTo("strings")
    assertThat(GitFileFormats.byExtension("res/values/strings.xml")).isEqualTo(ExportFormat.ANDROID_XML)
    assertThat(GitFileFormats.byExtension("shared/composeResources/values/strings.xml"))
      .isEqualTo(ExportFormat.COMPOSE_XML)
  }

  @Test
  fun `the format of a file that is not JSON follows its extension`() {
    assertThat(GitFileFormats.byExtension("lib/l10n/app_en.arb")).isEqualTo(ExportFormat.FLUTTER_ARB)
    assertThat(GitFileFormats.byExtension("i18n/en.json")).isNull()
    assertThat(GitFileFormats.extensions).containsExactly("json", "arb", "xml", "strings", "xcstrings")
  }

  private fun assertCounts(
    merged: GitMergedFile,
    changed: Int,
    added: Int,
  ) {
    assertThat(merged.changedKeys).isEqualTo(changed)
    assertThat(merged.addedKeys).isEqualTo(added)
  }

  @Test
  fun `every format names the keys of a file`() {
    val structured = """{"home":{"title":"T"},"steps":["a"],"flat.key":"F"}"""
    val android = "<resources><string name=\"auth_sign_in\">In</string><plurals name=\"items\"/></resources>"

    assertThat(json.keyNames(structured)).containsExactlyInAnyOrder("home.title", "steps[0]", "flat.key")
    assertThat(GitFileFormats.of(ExportFormat.JSON_I18NEXT).keyNames("""{"items_one":"1"}""")).contains("items")
    assertThat(arb.keyNames("""{"@@locale":"en","hello":"Hi","@hello":{}}""")).containsExactly("hello")
    assertThat(XcstringsGitFileFormat.keyNames("""{"strings":{"Hello":{}}}""")).containsExactly("Hello")
    assertThat(AndroidGitFileFormat.keyNames(android)).containsExactlyInAnyOrder("auth_sign_in", "items")
    assertThat(AppleStringsGitFileFormat.keyNames("\"hello\" = \"Hi\";\n")).containsExactly("hello")
    assertThat(json.keyNames("not json")).isEmpty()
  }
}
