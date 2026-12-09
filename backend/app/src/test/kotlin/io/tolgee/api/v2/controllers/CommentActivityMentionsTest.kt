package io.tolgee.api.v2.controllers

import io.tolgee.ProjectAuthControllerTest
import io.tolgee.development.testDataBuilder.data.CommentMentionsTestData
import io.tolgee.dtos.request.translation.comment.TranslationCommentWithLangKeyDto
import io.tolgee.fixtures.andAssertThatJson
import io.tolgee.fixtures.andIsCreated
import io.tolgee.fixtures.andIsOk
import io.tolgee.model.enums.TranslationCommentState
import io.tolgee.testing.annotations.ProjectJWTAuthTestMethod
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test

class CommentActivityMentionsTest : ProjectAuthControllerTest("/v2/projects/") {
  private lateinit var testData: CommentMentionsTestData

  private fun save() {
    testData = CommentMentionsTestData(isPublic = true)
    testDataService.saveTestData(testData.root)
    projectSupplier = { testData.project }
    userAccount = testData.user
  }

  @AfterEach
  fun cleanup() {
    testDataService.cleanTestData(testData.root)
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `comment activity carries the names of mentioned people`() {
    save()
    performProjectAuthPost(
      "translations/create-comment",
      TranslationCommentWithLangKeyDto(
        keyId = testData.greeting.self.id,
        languageId = testData.englishLanguage.id,
        text = "@[user:${testData.tom.self.id}] hi!",
        state = TranslationCommentState.NEEDS_RESOLUTION,
      ),
    ).andIsCreated

    performProjectAuthGet("activity").andIsOk.andAssertThatJson {
      node("_embedded.activities[0].type").isEqualTo("TRANSLATION_COMMENT_ADD")
      node("_embedded.activities[0].params.mentionedUsers").isArray.hasSize(1)
      node("_embedded.activities[0].params.mentionedUsers[0].id").isEqualTo(testData.tom.self.id)
      node("_embedded.activities[0].params.mentionedUsers[0].name").isEqualTo("Tom Novak")
    }
  }
}
