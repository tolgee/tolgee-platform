package io.tolgee.testing

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

class ParallelForkEnvironmentPostProcessorTest {
  @Test
  fun `neighbouring workers get different forks`() {
    assertThat(ParallelForkEnvironmentPostProcessor.forkIndex("7", "2")).isEqualTo(1)
    assertThat(ParallelForkEnvironmentPostProcessor.forkIndex("8", "2")).isEqualTo(0)
  }

  @Test
  fun `a run without parallel forks keeps the configured database`() {
    assertThat(ParallelForkEnvironmentPostProcessor.forkIndex("7", null)).isEqualTo(0)
    assertThat(ParallelForkEnvironmentPostProcessor.forkIndex(null, "2")).isEqualTo(0)
  }
}
