package io.tolgee.ee.component.gitIntegration

import io.tolgee.testing.assert
import net.javacrumbs.jsonunit.assertj.assertThatJson
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.Test

class JsonKeyFilterTest {
  @Test
  fun `keeps the keys the other file has`() {
    keep("""{"a":"A","b":"B","c":"C"}""", """{"c":"x","a":"y"}""").isEqualTo("""{"a":"A","c":"C"}""")
  }

  @Test
  fun `looks into nested objects`() {
    keep("""{"cart":{"items":"I","total":"T"},"hello":"H"}""", """{"cart":{"total":"x"}}""")
      .isEqualTo("""{"cart":{"total":"T"}}""")
  }

  @Test
  fun `drops an object none of whose keys is wanted`() {
    keep("""{"cart":{"items":"I"},"hello":"H"}""", """{"cart":{"total":"x"},"hello":"y"}""")
      .isEqualTo("""{"hello":"H"}""")
  }

  @Test
  fun `a flat key is not found in a nested file`() {
    JsonKeyFilter.keep("""{"cart.items":"I"}""", """{"cart":{"items":"x"}}""", pluralForms = false).assert.isNull()
  }

  @Test
  fun `keeps an array as a whole`() {
    keep("""{"steps":["One","Two"],"other":["x"]}""", """{"steps":["a"]}""").isEqualTo("""{"steps":["One","Two"]}""")
  }

  @Test
  fun `keeps a value whose kind differs, for the patch to refuse`() {
    keep("""{"cart":{"items":"I"}}""", """{"cart":"text"}""").isEqualTo("""{"cart":{"items":"I"}}""")
  }

  @Test
  fun `keeps another plural form of a wanted key`() {
    val exported = """{"item_one":"1","item_few":"2-4","item_other":"5","box_few":"b","item":"x"}"""
    keep(exported, """{"item_one":"x","item_other":"y"}""", pluralForms = true)
      .isEqualTo("""{"item_one":"1","item_few":"2-4","item_other":"5"}""")
  }

  @Test
  fun `the plural rule is for texts, not for objects`() {
    JsonKeyFilter
      .keep("""{"step_one":{"title":"A"}}""", """{"step_two":{"title":"x"}}""", pluralForms = true)
      .assert
      .isNull()
  }

  @Test
  fun `reads a file that starts with a byte order mark`() {
    keep("""{"a":"A","b":"B"}""", "\uFEFF" + """{"a":"x"}""").isEqualTo("""{"a":"A"}""")
  }

  @Test
  fun `a plural form is a key like any other without the plural rule`() {
    keep("""{"item_one":"1","item_few":"2-4"}""", """{"item_one":"x"}""").isEqualTo("""{"item_one":"1"}""")
  }

  @Test
  fun `writes the way the export does`() {
    JsonKeyFilter
      .keep("""{"a":"A","b":{"c":"C"}}""", """{"a":"x","b":{"c":"y"}}""", pluralForms = false)
      .assert
      .isEqualTo("{\n  \"a\": \"A\",\n  \"b\": {\n    \"c\": \"C\"\n  }\n}")
  }

  @Test
  fun `a reference that is not an object cannot be read`() {
    assertThatThrownBy { JsonKeyFilter.keep("""{"a":"A"}""", """["a"]""", pluralForms = false) }
      .isInstanceOf(GitFileMergeException::class.java)
    assertThatThrownBy { JsonKeyFilter.keep("""{"a":"A"}""", "not json", pluralForms = false) }
      .isInstanceOf(GitFileMergeException::class.java)
  }

  private fun keep(
    exported: String,
    reference: String,
    pluralForms: Boolean = false,
  ) = assertThatJson(JsonKeyFilter.keep(exported, reference, pluralForms)!!)
}
