package io.tolgee.unit

import io.tolgee.model.branching.snapshot.KeyMetaSnapshot
import io.tolgee.model.enums.BranchKeyMergeResolutionType
import io.tolgee.model.key.KeyMeta
import io.tolgee.testing.assert
import org.junit.jupiter.api.Test

class KeyMetaDescriptionMergeTest {
  @Test
  fun `empty and null descriptions are not a change`() {
    meta("").hasChanged(KeyMetaSnapshot(null)).assert.isFalse()
    meta(null).hasChanged(KeyMetaSnapshot("")).assert.isFalse()
  }

  @Test
  fun `empty and null descriptions do not conflict`() {
    meta("").isConflicting(meta("new"), KeyMetaSnapshot(null)).assert.isFalse()
    meta("new").isConflicting(meta(""), KeyMetaSnapshot(null)).assert.isFalse()
    meta("").isConflicting(meta(null), KeyMetaSnapshot("old")).assert.isFalse()
  }

  @Test
  fun `cleared and edited descriptions conflict`() {
    listOf("", null).forEach { cleared ->
      meta(cleared).isConflicting(meta("new"), KeyMetaSnapshot("old")).assert.isTrue()
      meta("new").isConflicting(meta(cleared), KeyMetaSnapshot("old")).assert.isTrue()
    }
  }

  @Test
  fun `keeps the target value when descriptions are equivalent`() {
    merge(source = "", target = "", base = "").assert.isEqualTo("")
    merge(source = null, target = "", base = null).assert.isEqualTo("")
    merge(source = "", target = null, base = null).assert.isNull()
  }

  @Test
  fun `unchanged empty description does not win over a changed one`() {
    merge(source = "", target = "new", base = null).assert.isEqualTo("new")
    merge(source = "new", target = "", base = null).assert.isEqualTo("new")
  }

  @Test
  fun `cleared description respects the resolution`() {
    listOf("", null).forEach { cleared ->
      merge(source = cleared, target = "new", base = "old").assert.isNull()
      merge(source = cleared, target = "new", base = "old", BranchKeyMergeResolutionType.TARGET)
        .assert
        .isEqualTo("new")
    }
  }

  private fun merge(
    source: String?,
    target: String?,
    base: String?,
    resolution: BranchKeyMergeResolutionType = BranchKeyMergeResolutionType.SOURCE,
  ): String? {
    val targetMeta = meta(target)
    targetMeta.merge(meta(source), KeyMetaSnapshot(base), resolution)
    return targetMeta.description
  }

  private fun meta(description: String?) = KeyMeta().also { it.description = description }
}
