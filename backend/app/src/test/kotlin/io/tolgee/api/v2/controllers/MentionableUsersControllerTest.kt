package io.tolgee.api.v2.controllers

import com.jayway.jsonpath.JsonPath
import io.tolgee.ProjectAuthControllerTest
import io.tolgee.development.testDataBuilder.data.CommentMentionsTestData
import io.tolgee.dtos.request.translation.comment.TranslationCommentDto
import io.tolgee.dtos.request.translation.comment.TranslationCommentWithLangKeyDto
import io.tolgee.fixtures.andAssertThatJson
import io.tolgee.fixtures.andIsCreated
import io.tolgee.fixtures.andIsForbidden
import io.tolgee.fixtures.andIsNotFound
import io.tolgee.fixtures.andIsOk
import io.tolgee.model.enums.TranslationCommentState
import io.tolgee.testing.annotations.ProjectJWTAuthTestMethod
import io.tolgee.testing.assert
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.web.servlet.ResultActions

class MentionableUsersControllerTest : ProjectAuthControllerTest("/v2/projects/") {
  private lateinit var testData: CommentMentionsTestData

  @Autowired
  lateinit var jdbcTemplate: JdbcTemplate

  private fun save(isPublic: Boolean = true) {
    testData = CommentMentionsTestData(isPublic)
    saveCreated()
  }

  private fun saveCreated() {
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
  fun `lists project members and community contributors`() {
    save()
    performProjectAuthGet("mentionable-users")
      .andIsOk
      .names()
      .assert
      .containsExactly("Anna Owner", "Clara Contributor", "Tom Novak", "Vera Viewer")
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `contributors of a private project are not listed`() {
    save(isPublic = false)
    performProjectAuthGet("mentionable-users")
      .andIsOk
      .names()
      .assert
      .containsExactly("Anna Owner", "Tom Novak", "Vera Viewer")
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `a public project lists organization members who see it only through public access`() {
    testData = CommentMentionsTestData()
    testData.addOrganizationMemberWithoutBaseAccess()
    saveCreated()
    performProjectAuthGet("mentionable-users")
      .andIsOk
      .names()
      .assert
      .contains("Otto Member")
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `a private project does not list organization members without access`() {
    testData = CommentMentionsTestData(isPublic = false)
    testData.addOrganizationMemberWithoutBaseAccess()
    saveCreated()
    performProjectAuthGet("mentionable-users")
      .andIsOk
      .names()
      .assert
      .doesNotContain("Otto Member")
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `search by name and username`() {
    save()
    performProjectAuthGet("mentionable-users?search=NOVAK").names().assert.containsExactly("Tom Novak")
    performProjectAuthGet("mentionable-users?search=tom.novak@").andAssertThatJson {
      node("_embedded.users").isArray.hasSize(1)
      node("_embedded.users[0].username").isEqualTo("tom.novak@mentions.test")
    }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `without members view the username is neither searched nor shown`() {
    save()
    userAccount = testData.tom.self
    performProjectAuthGet("mentionable-users?search=mentions.test").andAssertThatJson {
      node("_embedded").isAbsent()
    }
    performProjectAuthGet("mentionable-users?search=clara").andAssertThatJson {
      node("_embedded.users[0].name").isEqualTo("Clara Contributor")
      node("_embedded.users[0].username").isEqualTo("")
    }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `needs project access`() {
    save(isPublic = false)
    userAccount = testData.vera.self
    performProjectAuthGet("mentionable-users").andIsForbidden
    userAccount = testData.zed.self
    performProjectAuthGet("mentionable-users").andIsNotFound
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `a comment returns its mentioned users with their current names`() {
    save()
    val text = "@[user:${testData.tom.self.id}] and @[user:999999999], what do you think?"
    performProjectAuthPost(
      "translations/create-comment",
      TranslationCommentWithLangKeyDto(
        keyId = testData.greeting.self.id,
        languageId = testData.englishLanguage.id,
        text = text,
        state = TranslationCommentState.NEEDS_RESOLUTION,
      ),
    ).andIsCreated.andAssertThatJson {
      node("comment.text").isEqualTo("@[user:${testData.tom.self.id}] and , what do you think?")
      node("comment.mentionedUsers").isArray.hasSize(1)
      node("comment.mentionedUsers[0].name").isEqualTo("Tom Novak")
    }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `a mention of an organization member who sees a public project through public access is kept`() {
    testData = CommentMentionsTestData()
    val otto = testData.addOrganizationMemberWithoutBaseAccess()
    saveCreated()
    performProjectAuthPost(
      "translations/create-comment",
      TranslationCommentWithLangKeyDto(
        keyId = testData.greeting.self.id,
        languageId = testData.englishLanguage.id,
        text = "@[user:${otto.self.id}] hi",
        state = TranslationCommentState.NEEDS_RESOLUTION,
      ),
    ).andIsCreated.andAssertThatJson {
      node("comment.text").isEqualTo("@[user:${otto.self.id}] hi")
    }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `a mention of someone outside the project is not kept`() {
    save()
    performProjectAuthPost(
      "translations/create-comment",
      TranslationCommentWithLangKeyDto(
        keyId = testData.greeting.self.id,
        languageId = testData.englishLanguage.id,
        text = "@[user:${testData.zed.self.id}] hi",
        state = TranslationCommentState.NEEDS_RESOLUTION,
      ),
    ).andIsCreated.andAssertThatJson {
      node("comment.text").isEqualTo(" hi")
      node("comment.mentionedUsers").isArray.isEmpty()
    }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `a token written around another one does not mention someone outside the project`() {
    save()
    performProjectAuthPost(
      "translations/create-comment",
      TranslationCommentWithLangKeyDto(
        keyId = testData.greeting.self.id,
        languageId = testData.englishLanguage.id,
        text = "hi @[use@[user:0]r:${testData.zed.self.id}]",
        state = TranslationCommentState.NEEDS_RESOLUTION,
      ),
    ).andIsCreated.andAssertThatJson {
      node("comment.text").isEqualTo("hi ")
      node("comment.mentionedUsers").isArray.isEmpty()
    }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `a stored token of someone outside the project is not resolved`() {
    save()
    performProjectAuthPost(
      "translations/create-comment",
      TranslationCommentWithLangKeyDto(
        keyId = testData.greeting.self.id,
        languageId = testData.englishLanguage.id,
        text = "@[user:${testData.tom.self.id}] hi",
        state = TranslationCommentState.NEEDS_RESOLUTION,
      ),
    ).andIsCreated
    jdbcTemplate.update(
      "update translation_comment set text = text || ? where translation_id = ?",
      " @[user:${testData.zed.self.id}]",
      testData.greetingEn.self.id,
    )

    performProjectAuthGet("translations/${testData.greetingEn.self.id}/comments").andIsOk.andAssertThatJson {
      node("_embedded.translationComments[0].mentionedUsers").isArray.hasSize(1)
      node("_embedded.translationComments[0].mentionedUsers[0].name").isEqualTo("Tom Novak")
    }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `editing a comment does not keep a token written around another one`() {
    save()
    val commentId =
      executeInNewTransaction {
        val translation = translationService.get(testData.project.id, testData.greetingEn.self.id)
        translationCommentService
          .create(TranslationCommentDto("hi", TranslationCommentState.NEEDS_RESOLUTION), translation, testData.user)
          .id
      }

    performProjectAuthPut(
      "translations/${testData.greetingEn.self.id}/comments/$commentId",
      TranslationCommentDto("hi @[use@[user:0]r:${testData.zed.self.id}]", TranslationCommentState.NEEDS_RESOLUTION),
    ).andIsOk.andAssertThatJson {
      node("text").isEqualTo("hi ")
      node("mentionedUsers").isArray.isEmpty()
    }
  }

  private fun ResultActions.names(): List<String> =
    JsonPath.read(andReturn().response.contentAsString, "$._embedded.users[*].name")
}
