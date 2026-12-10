package io.tolgee.ee.component.gitIntegration

import io.tolgee.constants.Message
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.Test

class AndroidGitFileFormatTest {
  private val format = AndroidGitFileFormat

  private val exported =
    """
    |<?xml version="1.0" encoding="UTF-8" standalone="no"?>
    |<resources xmlns:xliff="urn:oasis:names:tc:xliff:document:1.2">
    |  <string name="hello">Hello</string>
    |  <!-- Shown in the cart -->
    |  <plurals name="items">
    |    <item quantity="one">%d item</item>
    |    <item quantity="other">%d items</item>
    |  </plurals>
    |  <string name="new_text">New</string>
    |</resources>
    |
    """.trimMargin()

  private val existing =
    """
    |<resources>
    |    <string name="hello">Hi</string>
    |    <!-- kept with its entry -->
    |    <string name="app_name" translatable="false">Tolgee > "App"</string>
    |    <string name="items">%d items</string>
    |    <integer name="columns">3</integer>
    |    <string-array name="mine">
    |        <item>One <b>bold</b></item>
    |        <item><![CDATA[</resources>]]></item>
    |    </string-array>
    |</resources>
    |
    """.trimMargin()

  @Test
  fun `a file that is not in the repository is written as exported`() {
    val merged = format.merge(null, exported)

    assertThat(merged.content).isEqualTo(exported)
    assertThat(merged.addedKeys).isEqualTo(3)
    assertThat(merged.changedKeys).isEqualTo(0)
  }

  @Test
  fun `the export is written whole and what it does not have follows as it was`() {
    val merged = format.merge(existing, exported)

    assertThat(merged.content).isEqualTo(
      exported.removeSuffix("</resources>\n") +
        """
        |  <!-- kept with its entry -->
        |    <string name="app_name" translatable="false">Tolgee > "App"</string>
        |  <integer name="columns">3</integer>
        |  <string-array name="mine">
        |        <item>One <b>bold</b></item>
        |        <item><![CDATA[</resources>]]></item>
        |    </string-array>
        |</resources>
        |
        """.trimMargin(),
    )
    assertThat(merged.changedKeys).isEqualTo(2)
    assertThat(merged.addedKeys).isEqualTo(1)
  }

  @Test
  fun `merging its own output changes nothing`() {
    val first = format.merge(existing, exported)

    val second = format.merge(first.content, exported)

    assertThat(second.content).isEqualTo(first.content)
    assertThat(second.changedKeys).isEqualTo(0)
    assertThat(second.addedKeys).isEqualTo(0)
  }

  @Test
  fun `kept entries are added to an export without any text`() {
    val empty = "<?xml version=\"1.0\"?>\n<resources xmlns:xliff=\"urn:x\"/>\n"

    val merged = format.merge("<resources><bool name=\"flag\">true</bool></resources>", empty)

    assertThat(merged.content)
      .isEqualTo(
        "<?xml version=\"1.0\"?>\n<resources xmlns:xliff=\"urn:x\">\n  <bool name=\"flag\">true</bool>\n</resources>\n",
      )
    assertThat(format.merge(merged.content, empty).content).isEqualTo(merged.content)
  }

  @Test
  fun `a repository file without resources is refused`() {
    assertThatThrownBy { format.merge("<manifest/>", exported) }
      .isInstanceOfSatisfying(GitFileMergeException::class.java) {
        assertThat(it.messageCode).isEqualTo(Message.GIT_REPOSITORY_FILE_INVALID)
      }
    assertThatThrownBy { format.merge("<resources><string name=\"a\">", exported) }
      .isInstanceOf(GitFileMergeException::class.java)
  }

  @Test
  fun `only the keys the reference has are kept`() {
    val kept = format.keepExisting(exported, existing)

    assertThat(kept).isEqualTo(
      """
      |<?xml version="1.0" encoding="UTF-8" standalone="no"?>
      |<resources xmlns:xliff="urn:oasis:names:tc:xliff:document:1.2">
      |  <string name="hello">Hello</string>
      |  <!-- Shown in the cart -->
      |  <plurals name="items">
      |    <item quantity="one">%d item</item>
      |    <item quantity="other">%d items</item>
      |  </plurals>
      |</resources>
      |
      """.trimMargin(),
    )
    assertThat(format.keepExisting(exported, "<resources><string name=\"other\">x</string></resources>")).isNull()
    assertThat(format.keepExisting(exported, "not xml")).isNull()
  }
}
