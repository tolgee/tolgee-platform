package io.tolgee.ee.component.gitIntegration

import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.Test

class AppleStringsGitFileFormatTest {
  private val format = AppleStringsGitFileFormat

  private val exportedStrings = "\"hello\" = \"Hello\";\n\n/* About the app */\n\"about\" = \"About\";\n\n"

  private val existingStrings =
    "/* Greeting */\n\"hello\" = \"Hi\";\n\n// mine\nmine = \"Mine; \\\"quoted\\\" = x\";\n\"items\" = \"%d items\";\n"

  private val exportedDict =
    """
    |<?xml version="1.0" encoding="UTF-8"?>
    |<!DOCTYPE plist PUBLIC "-//Apple//DTD PLIST 1.0//EN" "http://www.apple.com/DTDs/PropertyList-1.0.dtd">
    |
    |<plist version="1.0">
    |  <dict>
    |    <key>items</key>
    |    <dict>
    |      <key>NSStringLocalizedFormatKey</key>
    |      <string>%#@format@</string>
    |    </dict>
    |  </dict>
    |</plist>
    |
    """.trimMargin()

  private val existingDict =
    """
    |<plist version="1.0">
    |<dict>
    |	<key>items</key>
    |	<dict><key>old</key><string>x</string></dict>
    |	<!-- kept -->
    |	<key>mine &amp; yours</key>
    |	<dict>
    |		<key>NSStringLocalizedFormatKey</key>
    |		<string>%#@mine@</string>
    |	</dict>
    |</dict>
    |</plist>
    |
    """.trimMargin()

  @Test
  fun `a strings file is written whole and what the export does not have stays after the entry it followed`() {
    val merged = format.merge(existingStrings, exportedStrings)

    assertThat(merged.content).isEqualTo(
      "\"hello\" = \"Hello\";\n\n// mine\nmine = \"Mine; \\\"quoted\\\" = x\";\n\n\"items\" = \"%d items\";\n\n" +
        "/* About the app */\n\"about\" = \"About\";\n\n",
    )
    assertThat(merged.changedKeys).isEqualTo(1)
    assertThat(merged.addedKeys).isEqualTo(1)
  }

  @Test
  fun `a stringsdict file is written whole and what the export does not have follows`() {
    val merged = format.merge(existingDict, exportedDict)

    assertThat(merged.content).isEqualTo(
      exportedDict.removeSuffix("  </dict>\n</plist>\n") +
        "    <!-- kept -->\n\t<key>mine &amp; yours</key>\n\t<dict>\n\t\t<key>NSStringLocalizedFormatKey</key>\n" +
        "\t\t<string>%#@mine@</string>\n\t</dict>\n  </dict>\n</plist>\n",
    )
    assertThat(merged.changedKeys).isEqualTo(1)
    assertThat(merged.addedKeys).isEqualTo(0)
  }

  @Test
  fun `a key deleted in Tolgee stays where it was, so the file does not change`() {
    val pushed = "\"a\" = \"A\";\n\n\"b\" = \"B\";\n\n\"c\" = \"C\";\n\n"

    listOf("\"b\" = \"B\";\n\n\"c\" = \"C\";\n\n", "\"a\" = \"A\";\n\n\"c\" = \"C\";\n\n").forEach {
      val merged = format.merge(pushed, it)

      assertThat(merged.content).isEqualTo(pushed)
      assertThat(merged.changedKeys + merged.addedKeys).isEqualTo(0)
    }
  }

  @Test
  fun `merging its own output changes nothing`() {
    listOf(existingStrings to exportedStrings, existingDict to exportedDict).forEach { (existing, exported) ->
      val first = format.merge(existing, exported)

      val second = format.merge(first.content, exported)

      assertThat(second.content).isEqualTo(first.content)
      assertThat(second.changedKeys + second.addedKeys).isEqualTo(0)
    }
  }

  @Test
  fun `a key the other file of the pair now has leaves the file`() {
    assertThat(format.withoutKeysOf(existingStrings, exportedDict))
      .isEqualTo("/* Greeting */\n\"hello\" = \"Hi\";\n\n// mine\nmine = \"Mine; \\\"quoted\\\" = x\";\n")
    assertThat(format.withoutKeysOf(existingDict, "\"mine & yours\" = \"Ours\";\n"))
      .isEqualTo(existingDict.substringBefore("\t<!-- kept -->") + "</dict>\n</plist>\n")
    assertThat(
      format.withoutKeysOf(existingStrings, exportedStrings.replace("hello", "other")),
    ).isEqualTo(existingStrings)
  }

  @Test
  fun `keys on one line leave a stringsdict file without breaking it`() {
    val oneLine = "<plist><dict><key>hello</key><string>a</string> <key>about</key><string>b</string>\n</dict></plist>"

    assertThat(format.withoutKeysOf(oneLine, exportedStrings)).isEqualTo("<plist><dict></dict></plist>")
  }

  @Test
  fun `a stringsdict key written with a character reference is the same key`() {
    val dict = { key: String ->
      "<plist version=\"1.0\">\n<dict>\n\t<key>$key</key>\n\t<string>x</string>\n</dict>\n</plist>\n"
    }

    assertThat(format.keyNames(dict("caf&#233;"))).containsExactly("café")
    assertThat(format.keyNames(dict("caf&#xE9;"))).containsExactly("café")
  }

  @Test
  fun `a strings file with a byte order mark is read`() {
    val merged = format.merge("\uFEFF" + existingStrings, exportedStrings)

    assertThat(merged.content).startsWith("\"hello\" = \"Hello\";\n\n// mine\n").endsWith("\"about\" = \"About\";\n\n")
  }

  @Test
  fun `a strings file kept as a property list is refused, not mixed into the text file`() {
    val propertyList = "<plist version=\"1.0\"><dict><key>mine</key><string>Mine</string></dict></plist>"

    assertThatThrownBy { format.merge(propertyList, exportedStrings) }.isInstanceOf(GitFileMergeException::class.java)
  }

  @Test
  fun `the two files of a language go together`() {
    assertThat(format.companionOf("en.lproj/Localizable.strings")).isEqualTo("en.lproj/Localizable.stringsdict")
    assertThat(format.companionOf("en.lproj/Localizable.stringsdict")).isEqualTo("en.lproj/Localizable.strings")
    assertThat(AndroidGitFileFormat.companionOf("res/values/strings.xml")).isNull()
  }

  @Test
  fun `only the keys the reference has are kept`() {
    assertThat(format.keepExisting(exportedStrings, existingStrings)).isEqualTo("\"hello\" = \"Hello\";\n\n")
    assertThat(format.keepExisting(exportedStrings, "\"other\" = \"x\";")).isNull()
    assertThat(format.keepExisting(exportedDict, existingDict)).isEqualTo(exportedDict)
  }

  @Test
  fun `a repository file that cannot be read is refused`() {
    assertThatThrownBy { format.merge("\"hello\" = \"unfinished", exportedStrings) }
      .isInstanceOf(GitFileMergeException::class.java)
    assertThatThrownBy { format.merge("{\"json\": true}", exportedStrings) }
      .isInstanceOf(GitFileMergeException::class.java)
  }
}
