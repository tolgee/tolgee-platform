package io.tolgee.ee.component.gitIntegration

import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.Test

class JsonFilePatcherTest {
  @Test
  fun `replaces only the changed value`() {
    val original = "{\n    \"a\": \"A\",\n    \"b\": \"B\"\n}\n"
    val result = JsonFilePatcher.patch(original, """{"a":"A","b":"B2"}""")
    assertThat(result.content).isEqualTo("{\n    \"a\": \"A\",\n    \"b\": \"B2\"\n}\n")
    assertCounts(result, changed = 1, added = 0)
  }

  @Test
  fun `keeps the file when nothing differs`() {
    val original = "{\n    \"a\": \"A\",\n    \"b\": \"B\"\n}\n"
    val result = JsonFilePatcher.patch(original, """{"b":"B","a":"A"}""")
    assertThat(result.content).isEqualTo(original)
    assertCounts(result, changed = 0, added = 0)
  }

  @Test
  fun `adds a new key at the end with the neighbour's indent`() {
    val result = JsonFilePatcher.patch("{\n\t\"a\": \"A\"\n}", """{"a":"A","c":"C"}""")
    assertThat(result.content).isEqualTo("{\n\t\"a\": \"A\",\n\t\"c\": \"C\"\n}")
    assertCounts(result, changed = 0, added = 1)
  }

  @Test
  fun `adds a nested key at the end of its object`() {
    val original = "{\n  \"x\": {\n    \"a\": \"A\"\n  },\n  \"z\": \"Z\"\n}\n"
    val result = JsonFilePatcher.patch(original, """{"x":{"a":"A","b":"B"},"z":"Z"}""")
    assertThat(result.content)
      .isEqualTo("{\n  \"x\": {\n    \"a\": \"A\",\n    \"b\": \"B\"\n  },\n  \"z\": \"Z\"\n}\n")
    assertCounts(result, changed = 0, added = 1)
  }

  @Test
  fun `creates missing parent objects`() {
    val result = JsonFilePatcher.patch("{\n  \"a\": \"A\"\n}\n", """{"a":"A","x":{"y":"Y"}}""")
    assertThat(result.content).isEqualTo("{\n  \"a\": \"A\",\n  \"x\": {\n    \"y\": \"Y\"\n  }\n}\n")
    assertCounts(result, changed = 0, added = 1)
  }

  @Test
  fun `never removes a key`() {
    val original = """{"a":"A","dev":"D"}"""
    val result = JsonFilePatcher.patch(original, """{"a":"A"}""")
    assertThat(result.content).isEqualTo(original)
    assertCounts(result, changed = 0, added = 0)
  }

  @Test
  fun `skips null and empty exported values`() {
    val original = """{"a":"A","b":"B"}"""
    val result = JsonFilePatcher.patch(original, """{"a":null,"b":"","c":null,"d":{"e":""}}""")
    assertThat(result.content).isEqualTo(original)
    assertCounts(result, changed = 0, added = 0)
  }

  @Test
  fun `keeps CRLF, a BOM and a missing final newline`() {
    val bom = "\uFEFF"
    val result = JsonFilePatcher.patch("$bom{\r\n  \"a\": \"A\"\r\n}", """{"a":"A2","b":"B"}""")
    assertThat(result.content).isEqualTo("$bom{\r\n  \"a\": \"A2\",\r\n  \"b\": \"B\"\r\n}")
    assertCounts(result, changed = 1, added = 1)
  }

  @Test
  fun `keeps an inline object inline`() {
    val result =
      JsonFilePatcher.patch("""{ "x": { "a": "A" }, "z": "Z" }""", """{"x":{"a":"A2","b":"B"},"z":"Z"}""")
    assertThat(result.content).isEqualTo("""{ "x": { "a": "A2", "b": "B" }, "z": "Z" }""")
    assertCounts(result, changed = 1, added = 1)
  }

  @Test
  fun `keeps unicode escapes of untouched values`() {
    val escaped = "caf\\u00e9"
    val result = JsonFilePatcher.patch("""{"a":"$escaped","b":"B"}""", """{"a":"café","b":"B2"}""")
    assertThat(result.content).isEqualTo("""{"a":"$escaped","b":"B2"}""")
    assertCounts(result, changed = 1, added = 0)
  }

  @Test
  fun `escapes the new value`() {
    val result = JsonFilePatcher.patch("""{"a":"A"}""", """{"a":"say \"hi\"\n\ttab \\ slash / é"}""")
    assertThat(result.content).isEqualTo("""{"a":"say \"hi\"\n\ttab \\ slash / é"}""")
    assertCounts(result, changed = 1, added = 0)
  }

  @Test
  fun `treats a dotted flat key as one key`() {
    val result = JsonFilePatcher.patch("""{"a.b":"X"}""", """{"a.b":"Y"}""")
    assertThat(result.content).isEqualTo("""{"a.b":"Y"}""")
    assertCounts(result, changed = 1, added = 0)
  }

  @Test
  fun `replaces array items by position and appends new ones`() {
    val result = JsonFilePatcher.patch("""{"s":["A","B"]}""", """{"s":["A","B2","C"]}""")
    assertThat(result.content).isEqualTo("""{"s":["A","B2","C"]}""")
    assertCounts(result, changed = 1, added = 1)
  }

  @Test
  fun `keeps array positions when an item in between is empty`() {
    val appended = JsonFilePatcher.patch("""{"s":["A"]}""", """{"s":["A",null,"C",""]}""")
    assertThat(appended.content).isEqualTo("""{"s":["A",null,"C"]}""")
    assertCounts(appended, changed = 0, added = 1)

    val created = JsonFilePatcher.patch("""{"a":"A"}""", """{"a":"A","s":[null,"B"]}""")
    assertThat(created.content).isEqualTo("""{"a":"A","s":[null,"B"]}""")
    assertCounts(created, changed = 0, added = 1)
  }

  @Test
  fun `leaves a number or a boolean alone when its text is the same`() {
    val original = """{"n":2,"b":true,"s":"x"}"""
    val result = JsonFilePatcher.patch(original, """{"n":"2","b":"true","s":"x"}""")
    assertThat(result.content).isEqualTo(original)
    assertCounts(result, changed = 0, added = 0)
  }

  @Test
  fun `fills an empty object`() {
    val result = JsonFilePatcher.patch("{}", """{"a":"A"}""")
    assertThat(result.content).isEqualTo("{\n  \"a\": \"A\"\n}")
    assertCounts(result, changed = 0, added = 1)
  }

  @Test
  fun `patches the last one of duplicate keys`() {
    val result = JsonFilePatcher.patch("""{"a":"1","a":"2"}""", """{"a":"3"}""")
    assertThat(result.content).isEqualTo("""{"a":"1","a":"3"}""")
  }

  @Test
  fun `fails on invalid JSON`() {
    listOf("{\"a\": ", "", "{\"a\":\"A\"} trailing", "[\"a\"]", "{'a':'A'}").forEach { original ->
      assertThatThrownBy { JsonFilePatcher.patch(original, """{"a":"A"}""") }
        .describedAs(original)
        .isInstanceOfSatisfying(JsonPatchException::class.java) {
          assertThat(it.reason).isEqualTo(JsonPatchException.Reason.INVALID_JSON)
        }
    }
  }

  @Test
  fun `fails when a string meets an object`() {
    listOf(
      """{"a":{"b":"B"}}""" to """{"a":"A"}""",
      """{"a":"A"}""" to """{"a":{"b":"B"}}""",
      """{"a":["A"]}""" to """{"a":{"b":"B"}}""",
    ).forEach { (original, exported) ->
      assertThatThrownBy { JsonFilePatcher.patch(original, exported) }
        .describedAs(original)
        .isInstanceOfSatisfying(JsonPatchException::class.java) {
          assertThat(it.reason).isEqualTo(JsonPatchException.Reason.STRUCTURE_CONFLICT)
        }
    }
  }

  private fun assertCounts(
    result: JsonPatchResult,
    changed: Int,
    added: Int,
  ) {
    assertThat(result.changedKeys).describedAs("changed keys").isEqualTo(changed)
    assertThat(result.addedKeys).describedAs("added keys").isEqualTo(added)
  }
}
