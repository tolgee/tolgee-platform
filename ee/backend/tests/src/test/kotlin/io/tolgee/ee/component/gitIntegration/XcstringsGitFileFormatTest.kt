package io.tolgee.ee.component.gitIntegration

import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.Test

class XcstringsGitFileFormatTest {
  private val format = XcstringsGitFileFormat

  private val exported =
    """{"sourceLanguage":"en","version":"1.0","strings":{"item10":{"localizations":{"en":{"stringUnit":""" +
      """{"state":"translated","value":"Ten"}}}},"Hello":{"comment":"Greeting","localizations":{"en":""" +
      """{"stringUnit":{"state":"translated","value":"Hello"}}}}}}"""

  private val existing =
    """
    |{
    |  "sourceLanguage" : "en",
    |  "strings" : {
    |    "Hello" : {
    |      "extractionState" : "manual",
    |      "localizations" : {
    |        "de" : {
    |          "stringUnit" : {
    |            "state" : "translated",
    |            "value" : "Hallo"
    |          }
    |        },
    |        "en" : {
    |          "stringUnit" : {
    |            "state" : "translated",
    |            "value" : "Hi"
    |          }
    |        }
    |      }
    |    },
    |    "item2" : {
    |
    |    }
    |  },
    |  "version" : "1.0"
    |}
    """.trimMargin()

  @Test
  fun `a new file is written in Xcode's layout`() {
    val merged = format.merge(null, exported)

    assertThat(merged.content).isEqualTo(
      """
      |{
      |  "sourceLanguage" : "en",
      |  "strings" : {
      |    "Hello" : {
      |      "comment" : "Greeting",
      |      "localizations" : {
      |        "en" : {
      |          "stringUnit" : {
      |            "state" : "translated",
      |            "value" : "Hello"
      |          }
      |        }
      |      }
      |    },
      |    "item10" : {
      |      "localizations" : {
      |        "en" : {
      |          "stringUnit" : {
      |            "state" : "translated",
      |            "value" : "Ten"
      |          }
      |        }
      |      }
      |    }
      |  },
      |  "version" : "1.0"
      |}
      """.trimMargin(),
    )
    assertThat(merged.addedKeys).isEqualTo(2)
  }

  @Test
  fun `the export is merged into the file, and what it does not have stays`() {
    val merged = format.merge(existing, exported)

    assertThat(merged.content).isEqualTo(
      existing
        .replace("\"value\" : \"Hi\"", "\"value\" : \"Hello\"")
        .replace("\"Hello\" : {\n", "\"Hello\" : {\n      \"comment\" : \"Greeting\",\n")
        .replace(
          "    \"item2\" : {\n\n    }",
          "    \"item2\" : {\n\n    },\n    \"item10\" : {\n      \"localizations\" : {\n        \"en\" : {\n" +
            "          \"stringUnit\" : {\n            \"state\" : \"translated\",\n            \"value\" : \"Ten\"\n" +
            "          }\n        }\n      }\n    }",
        ),
    )
    assertThat(merged.changedKeys).isEqualTo(1)
    assertThat(merged.addedKeys).isEqualTo(1)
  }

  @Test
  fun `a file saved by Xcode changes only where a text changed`() {
    val saved = javaClass.getResource("/gitIntegration/XcodeSaved.xcstrings")!!.readText()
    val change =
      """{"strings":{"Hello":{"localizations":{"en":{"stringUnit":{"state":"translated","value":"Hi"}}}}}}"""

    val merged = format.merge(saved, change)

    assertThat(merged.content).isEqualTo(saved.replace("\"value\" : \"[local] Hello\"", "\"value\" : \"Hi\""))
    assertThat(merged.changedKeys).isEqualTo(1)
  }

  @Test
  fun `a file that already has everything is left as it is`() {
    val first = format.merge(existing, exported).content
    val savedDifferently = first.replace(" : ", ": ")

    assertThat(format.merge(first, exported).content).isEqualTo(first)
    assertThat(format.merge(savedDifferently, exported).content).isEqualTo(savedDifferently)
  }

  @Test
  fun `only the keys the reference has are kept`() {
    assertThat(format.keepExisting(exported, existing)).contains("\"Hello\"").doesNotContain("item10")
    assertThat(format.keepExisting(exported, """{"strings":{"other":{}}}""")).isNull()
    assertThat(format.keepExisting(exported, "not json")).isNull()
  }

  @Test
  fun `a repository file that is not a JSON object is refused`() {
    assertThatThrownBy { format.merge("[]", exported) }.isInstanceOf(GitFileMergeException::class.java)
  }
}
