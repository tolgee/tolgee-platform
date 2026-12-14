package io.tolgee.mcp.tools

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

class GitPreviewLinesTest {
  @Test
  fun `a changed line is told with the line it replaces`() {
    val (removed, added) = changedLines(listOf("{", "  \"a\": \"Hi\",", "}"), listOf("{", "  \"a\": \"Hello\",", "}"))

    assertThat(removed).containsExactly("  \"a\": \"Hi\",")
    assertThat(added).containsExactly("  \"a\": \"Hello\",")
  }

  @Test
  fun `an added line that also stands elsewhere in the file is told`() {
    val save = "    \"save\": \"Save\""
    val before = listOf("{", "  \"home\": {", save, "  },", "  \"settings\": {", "  }", "}")
    val after = listOf("{", "  \"home\": {", save, "  },", "  \"settings\": {", save, "  }", "}")

    val (removed, added) = changedLines(before, after)

    assertThat(removed).isEmpty()
    assertThat(added).containsExactly(save)
  }

  @Test
  fun `a file that does not change has no lines to tell`() {
    val lines = listOf("{", "}")

    assertThat(changedLines(lines, lines)).isEqualTo(emptyList<String>() to emptyList<String>())
  }

  @Test
  fun `a new file is all added`() {
    val (removed, added) = changedLines(emptyList(), listOf("{", "}"))

    assertThat(removed).isEmpty()
    assertThat(added).containsExactly("{", "}")
  }
}
