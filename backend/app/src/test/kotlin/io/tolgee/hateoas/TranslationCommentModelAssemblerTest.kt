package io.tolgee.hateoas

import io.tolgee.AbstractSpringTest
import io.tolgee.batch.BatchJobConcurrentLauncher
import io.tolgee.development.testDataBuilder.data.CommentMentionsTestData
import io.tolgee.dtos.request.translation.comment.TranslationCommentDto
import io.tolgee.hateoas.translations.comments.TranslationCommentModelAssembler
import io.tolgee.model.enums.TranslationCommentState
import io.tolgee.model.translation.TranslationComment
import io.tolgee.testing.assert
import org.hibernate.SessionFactory
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest

@SpringBootTest(
  properties = [
    "spring.jpa.properties.hibernate.generate_statistics=true",
    "logging.level.org.hibernate.engine.internal.StatisticalLoggingSessionEventListener=WARN",
    "spring.jpa.show-sql=true",
    // keep in sync with LanguageServiceTest properties to share Spring test context
    "tolgee.machine-translation.free-credits-amount=100000",
  ],
)
class TranslationCommentModelAssemblerTest : AbstractSpringTest() {
  private lateinit var testData: CommentMentionsTestData

  @Autowired
  lateinit var assembler: TranslationCommentModelAssembler

  @Autowired
  lateinit var sessionFactory: SessionFactory

  @Autowired
  lateinit var batchJobConcurrentLauncher: BatchJobConcurrentLauncher

  @AfterEach
  fun cleanup() {
    batchJobConcurrentLauncher.pause = false
    testDataService.cleanTestData(testData.root)
  }

  @Test
  fun `a page of comments loads the mentioned people in one query`() {
    batchJobConcurrentLauncher.pause = true
    testData = CommentMentionsTestData()
    testDataService.saveTestData(testData.root)
    val tom = testData.tom.self.id
    val vera = testData.vera.self.id
    executeInNewTransaction {
      val translation = translationService.get(testData.project.id, testData.greetingEn.self.id)
      repeat(10) {
        translationCommentService.create(
          TranslationCommentDto("@[user:$tom] and @[user:$vera] number $it", TranslationCommentState.NEEDS_RESOLUTION),
          translation,
          testData.user,
        )
      }
    }

    executeInNewTransaction {
      val comments =
        entityManager
          .createQuery(
            "from TranslationComment c join fetch c.author join fetch c.translation t join fetch t.key k join fetch k.project",
            TranslationComment::class.java,
          ).resultList
      sessionFactory.statistics.clear()

      val models = assembler.forPage(comments).let { pageAssembler -> comments.map { pageAssembler.toModel(it) } }

      models.map { model -> model.mentionedUsers.map { it.id } }.assert.allMatch { it == listOf(tom, vera) }
      sessionFactory.statistics.prepareStatementCount.assert
        .isLessThan(3)
    }
  }
}
