package io.tolgee.unit.branching

import io.tolgee.model.enums.BranchKeyMergeResolutionType
import io.tolgee.service.branching.mergeByKey
import io.tolgee.testing.assert
import org.junit.jupiter.api.Test

class MergeByKeyTest {
  @Test
  fun `an entry removed on one side and changed on the other is kept`() {
    BranchKeyMergeResolutionType.entries.forEach { resolution ->
      mergeByKey(mapOf(1 to "old"), emptyMap(), mapOf(1 to "new"), resolution).assert.isEqualTo(mapOf(1 to "new"))
      mergeByKey(mapOf(1 to "old"), mapOf(1 to "new"), emptyMap(), resolution).assert.isEqualTo(mapOf(1 to "new"))
    }
  }

  @Test
  fun `an entry removed on one side and unchanged on the other is removed`() {
    BranchKeyMergeResolutionType.entries.forEach { resolution ->
      mergeByKey(mapOf(1 to "old"), emptyMap(), mapOf(1 to "old"), resolution).assert.isEmpty()
      mergeByKey(mapOf(1 to "old"), mapOf(1 to "old"), emptyMap(), resolution).assert.isEmpty()
    }
  }
}
