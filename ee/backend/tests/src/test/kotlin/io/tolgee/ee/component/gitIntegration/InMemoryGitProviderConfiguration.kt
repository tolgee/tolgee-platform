package io.tolgee.ee.component.gitIntegration

import org.springframework.boot.test.context.TestConfiguration
import org.springframework.context.annotation.Bean

@TestConfiguration
class InMemoryGitProviderConfiguration {
  @Bean
  fun inMemoryGitProvider() = InMemoryGitProvider()
}
