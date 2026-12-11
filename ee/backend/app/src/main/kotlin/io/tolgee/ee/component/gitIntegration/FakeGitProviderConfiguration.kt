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
  fun fakeGitProvider(): InMemoryGitProvider = InMemoryGitProvider { FILES_OF_REPOSITORY[it] ?: INITIAL_FILES }

  companion object {
    /** A repository that has no translation files yet. */
    const val REPOSITORY_WITHOUT_TRANSLATIONS = "tolgee/web"

    val INITIAL_FILES =
      mapOf(
        "i18n/en.json" to """{"hello":"Hi","cart":{"items":"Items"}}""",
        "i18n/cs.json" to """{"hello":"Ahoj","cart":{"items":"Položky"}}""",
      )
    private val FILES_OF_REPOSITORY = mapOf(REPOSITORY_WITHOUT_TRANSLATIONS to mapOf("README.md" to "# Web"))
  }
}
