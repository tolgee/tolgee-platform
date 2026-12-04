package io.tolgee.ee.component.gitIntegration

import org.springframework.boot.test.context.TestConfiguration
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Primary

@TestConfiguration
class InMemoryGitProviderConfiguration {
  @Bean
  @Primary
  fun inMemoryGitProvider() = InMemoryGitProvider()
}
