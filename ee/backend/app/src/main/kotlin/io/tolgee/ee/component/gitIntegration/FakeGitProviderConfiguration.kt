package io.tolgee.ee.component.gitIntegration

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.context.annotation.Primary

/** Replaces GitHub with a provider in memory, for the E2E backend. */
@Configuration
@ConditionalOnProperty(name = ["tolgee.internal.fake-git-provider"], havingValue = "true")
class FakeGitProviderConfiguration {
  @Bean
  @Primary
  fun fakeGitProvider(): InMemoryGitProvider = InMemoryGitProvider(INITIAL_FILES)

  companion object {
    val INITIAL_FILES =
      mapOf(
        "i18n/en.json" to """{"hello":"Hi","cart":{"items":"Items"}}""",
        "i18n/cs.json" to """{"hello":"Ahoj","cart":{"items":"Položky"}}""",
      )
  }
}
