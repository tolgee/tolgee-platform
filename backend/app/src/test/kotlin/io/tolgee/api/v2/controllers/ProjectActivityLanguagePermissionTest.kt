package io.tolgee.api.v2.controllers

import io.tolgee.ActivityTestUtil
import io.tolgee.ProjectAuthControllerTest
import io.tolgee.activity.annotation.ActivityEntityDescribingPaths
import io.tolgee.activity.annotation.ActivityLoggedEntity
import io.tolgee.development.testDataBuilder.data.TranslationCommentsTestData
import io.tolgee.dtos.request.key.CreateKeyDto
import io.tolgee.dtos.request.translation.SetTranslationsWithKeyDto
import io.tolgee.dtos.request.translation.comment.TranslationCommentWithLangKeyDto
import io.tolgee.fixtures.andAssertThatJson
import io.tolgee.fixtures.andGetContentAsString
import io.tolgee.fixtures.andIsCreated
import io.tolgee.fixtures.andIsNotFound
import io.tolgee.fixtures.andIsOk
import io.tolgee.fixtures.node
import io.tolgee.model.Language
import io.tolgee.model.UserAccount
import io.tolgee.repository.activity.ActivityModifiedEntityRepository.Companion.NOT_IN_HIDDEN_LANGUAGE
import io.tolgee.testing.annotations.ProjectJWTAuthTestMethod
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.jdbc.core.JdbcTemplate

class ProjectActivityLanguagePermissionTest : ProjectAuthControllerTest("/v2/projects/") {
  @Autowired
  private lateinit var activityUtil: ActivityTestUtil

  @Autowired
  private lateinit var jdbcTemplate: JdbcTemplate

  private lateinit var testData: TranslationCommentsTestData
  private lateinit var englishOnlyCommenter: UserAccount
  private lateinit var bothLanguagesCommenter: UserAccount

  @BeforeEach
  fun setup() {
    testData = TranslationCommentsTestData()
    englishOnlyCommenter = testData.addEnglishOnlyCommenter()
    bothLanguagesCommenter =
      testData.addCommenterWithViewLanguages(
        "both-languages-commenter",
        testData.englishLanguage,
        testData.czechLanguage,
      )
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
  fun `feed leaves out activities in languages the user cannot view`() {
    setTranslations("cs" to "tajny text")
    addComment(testData.czechLanguage)
    setTranslations("en" to "public text")

    userAccount = englishOnlyCommenter
    val feed =
      performProjectAuthGet("activity?sort=id,desc").andIsOk.andAssertThatJson {
        node("page.totalElements").isEqualTo(2)
        node("_embedded.activities[0].modifiedEntities.Translation[0].modifications.text.new").isEqualTo("public text")
        node("_embedded.activities[1].modifiedEntities.Translation") {
          isArray.hasSize(1)
          node("[0].modifications.outdated.new").isEqualTo(true)
        }
      }
    assertThat(feed.andGetContentAsString).doesNotContain("tajny text", "A comment")

    listOf(testData.user, bothLanguagesCommenter).forEach {
      userAccount = it
      performProjectAuthGet("activity").andIsOk.andAssertThatJson { node("page.totalElements").isEqualTo(3) }
    }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `activity in several languages shows only the ones the user can view`() {
    val revisionId = setTranslations("cs" to "tajny text", "en" to "public text")

    assertVisibleTranslationCount(englishOnlyCommenter, revisionId, 1)
    assertVisibleTranslationCount(bothLanguagesCommenter, revisionId, 2)
    assertVisibleTranslationCount(testData.user, revisionId, 2)
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `counts leave out languages the user cannot view`() {
    makeImportRevision(setTranslations("cs" to "tajny text", "en" to "public text"))

    assertTranslationCounts(englishOnlyCommenter, 1)
    assertTranslationCounts(bothLanguagesCommenter, 2)
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `shows changes without a language to a user with limited languages`() {
    performProjectAuthPost(
      "keys/create",
      CreateKeyDto(name = "new key", translations = mapOf("cs" to "tajny text")),
    ).andIsCreated
    val revisionId = activityUtil.getLastRevision()!!.id

    userAccount = englishOnlyCommenter
    performProjectAuthGet("activity").andIsOk.andAssertThatJson {
      node("page.totalElements").isEqualTo(1)
      node("_embedded.activities[0].modifiedEntities.Key").isArray.hasSize(1)
      node("_embedded.activities[0].modifiedEntities.Translation").isAbsent()
    }
    performProjectAuthGet("activity/revisions/$revisionId").andIsOk.andAssertThatJson {
      node("modifiedEntities.Key").isArray.hasSize(1)
      node("modifiedEntities.Translation").isAbsent()
    }
    performProjectAuthGet("activity/revisions/$revisionId/modified-entities?filterEntityClass=Key")
      .andIsOk
      .andAssertThatJson { node("page.totalElements").isEqualTo(1) }
    performProjectAuthGet("activity/revisions/$revisionId/modified-entities?filterEntityClass=Translation")
      .andIsOk
      .andAssertThatJson { node("page.totalElements").isEqualTo(0) }
  }

  @Test
  fun `language filter covers every logged entity with a translation or a language`() {
    val entitiesWithLanguage =
      entityManager.metamodel.entities
        .map { it.javaType }
        .filter { it.isAnnotationPresent(ActivityLoggedEntity::class.java) }
        .filter { entity ->
          val paths = entity.getAnnotation(ActivityEntityDescribingPaths::class.java)?.paths.orEmpty()
          paths.any { it.substringBefore("=") in listOf("translation", "language") }
        }.map { it.simpleName }
    val entitiesWithoutTranslationContent = listOf("Task")

    val filteredEntities =
      Regex("'(\\w+)'")
        .findAll(NOT_IN_HIDDEN_LANGUAGE.substringBefore("coalesce"))
        .map { it.groupValues[1] }
        .toList()
    assertThat(filteredEntities).containsExactlyInAnyOrderElementsOf(
      entitiesWithLanguage - entitiesWithoutTranslationContent,
    )
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `revision with only hidden languages is not found`() {
    val revisionId = addComment(testData.czechLanguage)

    userAccount = englishOnlyCommenter
    performProjectAuthGet("activity/revisions/$revisionId").andIsNotFound
    performProjectAuthGet("activity/revisions/$revisionId/modified-entities").andIsNotFound

    userAccount = bothLanguagesCommenter
    performProjectAuthGet("activity/revisions/$revisionId").andIsOk
    performProjectAuthGet("activity/revisions/$revisionId/modified-entities").andIsOk
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `finds the language of comments logged without the language relation`() {
    addComment(testData.czechLanguage)
    val englishRevisionId = addComment(testData.englishLanguage)
    jdbcTemplate.update(
      "update activity_modified_entity set describing_relations = describing_relations - 'language' " +
        "where entity_class = 'TranslationComment'",
    )

    userAccount = englishOnlyCommenter
    performProjectAuthGet("activity").andIsOk.andAssertThatJson {
      node("page.totalElements").isEqualTo(1)
      node("_embedded.activities[0].revisionId").isEqualTo(englishRevisionId)
      node("_embedded.activities[0].modifiedEntities.TranslationComment").isArray.hasSize(1)
    }
  }

  private fun assertVisibleTranslationCount(
    user: UserAccount,
    revisionId: Long,
    count: Int,
  ) {
    userAccount = user
    performProjectAuthGet("activity").andIsOk.andAssertThatJson {
      node("_embedded.activities[0].modifiedEntities.Translation").isArray.hasSize(count)
    }
    performProjectAuthGet("activity/revisions/$revisionId").andIsOk.andAssertThatJson {
      node("modifiedEntities.Translation").isArray.hasSize(count)
    }
    performProjectAuthGet("activity/revisions/$revisionId/modified-entities").andIsOk.andAssertThatJson {
      node("page.totalElements").isEqualTo(count)
      node("_embedded.modifiedEntities").isArray.hasSize(count)
    }
  }

  private fun makeImportRevision(revisionId: Long) {
    jdbcTemplate.update("update activity_revision set type = 'IMPORT' where id = ?", revisionId)
  }

  private fun assertTranslationCounts(
    user: UserAccount,
    count: Int,
  ) {
    userAccount = user
    performProjectAuthGet("activity").andIsOk.andAssertThatJson {
      node("_embedded.activities[0].counts.Translation").isEqualTo(count)
      node("_embedded.activities[0].params.TranslationCount").isEqualTo(count)
    }
  }

  private fun setTranslations(vararg translations: Pair<String, String>): Long {
    performProjectAuthPut(
      "translations",
      SetTranslationsWithKeyDto(key = testData.aKey.name, translations = mapOf(*translations)),
    ).andIsOk
    return activityUtil.getLastRevision()!!.id
  }

  private fun addComment(language: Language): Long {
    performProjectAuthPost(
      "translations/create-comment",
      TranslationCommentWithLangKeyDto(testData.aKey.id, language.id, text = "A comment"),
    ).andIsCreated
    return activityUtil.getLastRevision()!!.id
  }
}
