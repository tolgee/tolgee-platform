package io.tolgee.activity

import io.tolgee.AbstractSpringTest
import io.tolgee.ActivityTestUtil
import io.tolgee.activity.data.ActivityType
import io.tolgee.component.ActivityHolderProvider
import io.tolgee.development.testDataBuilder.data.TranslationsTestData
import io.tolgee.model.translation.Translation
import io.tolgee.util.executeInNewRepeatableTransaction
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.mock.web.MockHttpServletRequest
import org.springframework.web.context.request.RequestContextHolder
import org.springframework.web.context.request.ServletRequestAttributes

@SpringBootTest
class ActivityRetryTest : AbstractSpringTest() {
  @Autowired
  private lateinit var activityUtil: ActivityTestUtil

  @Autowired
  private lateinit var activityHolderProvider: ActivityHolderProvider

  private lateinit var testData: TranslationsTestData

  private lateinit var request: ServletRequestAttributes

  @BeforeEach
  fun setup() {
    testData = TranslationsTestData()
    testDataService.saveTestData(testData.root)
    request = ServletRequestAttributes(MockHttpServletRequest())
    RequestContextHolder.setRequestAttributes(request)
  }

  @AfterEach
  fun cleanup() {
    request.requestCompleted()
    RequestContextHolder.resetRequestAttributes()
    testDataService.cleanTestData(testData.root)
  }

  @Test
  fun `a retried transaction in a request stores one revision with only the last attempt's changes`() {
    val lastRevisionBefore = executeInNewTransaction { activityUtil.getLastRevision()?.id ?: 0L }
    var attempts = 0

    executeInNewRepeatableTransaction(platformTransactionManager) {
      attempts++
      if (attempts == 1) {
        activityUtil.failCommitOnceAfterActivityStored()
      }
      activityHolderProvider.getActivityHolder().activity = ActivityType.SET_TRANSLATIONS
      entityManager.find(Translation::class.java, testData.aKeyGermanTranslation.id).text = "attempt $attempts"
    }

    assertThat(attempts).isEqualTo(2)
    executeInNewTransaction {
      val revisions = activityUtil.findRevisionsAfter(lastRevisionBefore)
      assertThat(revisions).hasSize(1)
      assertThat(revisions.single().type).isEqualTo(ActivityType.SET_TRANSLATIONS)
      assertThat(revisions.single().modifiedEntities.map { it.modifications["text"]?.new })
        .containsExactly("attempt 2")
    }
  }
}
