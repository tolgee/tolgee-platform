package io.tolgee.ee.service.translationMemory

import io.tolgee.AbstractSpringTest
import io.tolgee.development.testDataBuilder.data.TranslationMemoryLongTextTestData
import io.tolgee.service.translation.TranslationMemoryService
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.data.domain.PageRequest
import org.springframework.transaction.annotation.Transactional

@SpringBootTest
@Transactional
class TranslationMemoryLongTextEeTest : AbstractSpringTest() {
  @Autowired
  private lateinit var translationMemoryService: TranslationMemoryService

  private lateinit var testData: TranslationMemoryLongTextTestData

  @BeforeEach
  fun setup() {
    testData = TranslationMemoryLongTextTestData()
    testDataService.saveTestData(testData.root)
  }

  @AfterEach
  fun cleanup() {
    testDataService.cleanTestData(testData.root)
  }

  @Test
  fun `long text gets its near-duplicate as a suggestion`() {
    assertThat(suggestions(testData.longText + " and one more sentence")).containsExactly("Langer Text")
  }

  @Test
  fun `long repetitive text still matches its short source row`() {
    assertThat(suggestions("${testData.phrase} ".repeat(30))).containsExactly("Kurzer Text")
  }

  private fun suggestions(baseText: String) =
    translationMemoryService
      .getSuggestions(
        baseTranslationText = baseText,
        isPlural = false,
        keyId = null,
        projectId = testData.project.id,
        organizationId = testData.project.organizationOwner.id,
        targetLanguageTag = "de",
        pageable = PageRequest.of(0, 10),
      ).content
      .map { it.targetTranslationText }
}
