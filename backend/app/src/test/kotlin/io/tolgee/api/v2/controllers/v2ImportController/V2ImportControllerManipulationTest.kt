package io.tolgee.api.v2.controllers.v2ImportController

import io.tolgee.ProjectAuthControllerTest
import io.tolgee.constants.Message
import io.tolgee.development.testDataBuilder.data.dataImport.ImportNamespaceSelectionTestData
import io.tolgee.development.testDataBuilder.data.dataImport.ImportNamespacesTestData
import io.tolgee.development.testDataBuilder.data.dataImport.ImportTestData
import io.tolgee.fixtures.andAssertThatJson
import io.tolgee.fixtures.andHasErrorMessage
import io.tolgee.fixtures.andIsForbidden
import io.tolgee.fixtures.andIsOk
import io.tolgee.fixtures.node
import io.tolgee.testing.annotations.ProjectJWTAuthTestMethod
import io.tolgee.testing.assert
import io.tolgee.testing.assertions.Assertions.assertThat
import io.tolgee.util.performImport
import org.junit.jupiter.api.Test
import org.springframework.core.io.ClassPathResource

class V2ImportControllerManipulationTest : ProjectAuthControllerTest("/v2/projects/") {
  @Test
  fun `it deletes import`() {
    val testData = ImportTestData()
    testDataService.saveTestData(testData.root)
    val user =
      testData.root.data.userAccounts[0]
        .self
    val projectId = testData.project.id

    loginAsUser(user.username)

    performAuthDelete("/v2/projects/$projectId/import", null).andIsOk
    assertThat(importService.find(projectId, user.id)).isNull()
  }

  @Test
  fun `it deletes import language`() {
    val testData = ImportTestData()
    testDataService.saveTestData(testData.root)
    val user =
      testData.root.data.userAccounts[0]
        .self
    val projectId = testData.project.id
    loginAsUser(user.username)
    val path = "/v2/projects/$projectId/import/result/languages/${testData.importEnglish.id}"
    performAuthDelete(path, null).andIsOk
    assertThat(importService.findLanguage(testData.importEnglish.id)).isNull()
  }

  @Test
  fun `it resolves import translation conflict (override)`() {
    val testData = ImportTestData()
    testDataService.saveTestData(testData.root)
    val user =
      testData.root.data.userAccounts[0]
        .self
    val projectId = testData.project.id
    loginAsUser(user.username)
    val path =
      "/v2/projects/$projectId/import/result/languages/${testData.importEnglish.id}" +
        "/translations/${testData.translationWithConflict.id}/resolve/set-override"
    performAuthPut(path, null).andIsOk
    val translation = importService.findTranslation(testData.translationWithConflict.id)
    assertThat(translation?.resolved).isTrue
    assertThat(translation?.override).isTrue
  }

  @Test
  fun `it resolves import translation conflict (keep)`() {
    val testData = ImportTestData()
    testDataService.saveTestData(testData.root)
    val user =
      testData.root.data.userAccounts[0]
        .self
    val projectId = testData.project.id
    loginAsUser(user.username)
    val path =
      "/v2/projects/$projectId/import/result/languages/${testData.importEnglish.id}" +
        "/translations/${testData.translationWithConflict.id}/resolve/set-keep-existing"
    performAuthPut(path, null).andIsOk
    val translation = importService.findTranslation(testData.translationWithConflict.id)
    assertThat(translation?.resolved).isTrue
    assertThat(translation?.override).isFalse
  }

  @Test
  fun `it resolves all language translation conflicts (override)`() {
    val testData = ImportTestData()
    testDataService.saveTestData(testData.root)
    val user =
      testData.root.data.userAccounts[0]
        .self
    val projectId = testData.project.id
    loginAsUser(user.username)
    val path = "/v2/projects/$projectId/import/result/languages/${testData.importEnglish.id}/resolve-all/set-override"
    performAuthPut(path, null).andIsOk
    val translation = importService.findTranslation(testData.translationWithConflict.id)
    assertThat(translation?.resolved).isTrue
    assertThat(translation?.override).isTrue
  }

  @Test
  fun `it resolves all language translation conflicts (keep)`() {
    val testData = ImportTestData()
    testDataService.saveTestData(testData.root)
    val user =
      testData.root.data.userAccounts[0]
        .self
    val projectId = testData.project.id
    loginAsUser(user.username)
    val path =
      "/v2/projects/$projectId/import/result/languages/" +
        "${testData.importEnglish.id}/resolve-all/set-keep-existing"
    performAuthPut(path, null).andIsOk
    val translation = importService.findTranslation(testData.translationWithConflict.id)
    assertThat(translation?.resolved).isTrue
    assertThat(translation?.override).isFalse
  }

  @Test
  fun `it selects language`() {
    val testData = ImportTestData()
    testData.setAllResolved()
    testData.setAllOverride()
    testDataService.saveTestData(testData.root)
    val user =
      testData.root.data.userAccounts[0]
        .self
    val projectId = testData.project.id
    loginAsUser(user.username)
    val path =
      "/v2/projects/$projectId/import/result/languages/${testData.importFrench.id}/" +
        "select-existing/${testData.french.id}"
    performAuthPut(path, null).andIsOk
    assertThat(importService.findLanguage(testData.importFrench.id)?.existingLanguage)
      .isEqualTo(testData.french)
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `it selects namespace, resets conflicts`() {
    val testData = ImportNamespacesTestData()
    testDataService.saveTestData(testData.root)
    projectSupplier = { testData.project }
    userAccount = testData.userAccount
    val path = "import/result/files/${testData.defaultNsFile.id}/select-namespace"
    performProjectAuthPut(path, mapOf("namespace" to "new-ns")).andIsOk

    executeInNewTransaction {
      val file =
        importService.findFile(projectId = project.id, authorId = userAccount!!.id, testData.defaultNsFile.id)!!
      assertThat(file.namespace)
        .isEqualTo("new-ns")
      val importLanguage =
        file.languages
          .find { it.name == "de" }!!
      importLanguage.translations
        .any { it.conflict != null }
        .assert
        .isEqualTo(false)
    }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `it marks keys existing in selected namespace as importable when createNewKeys is disabled`() {
    val testData = ImportNamespaceSelectionTestData()
    testDataService.saveTestData(testData.root)
    projectSupplier = { testData.project }
    userAccount = testData.userAccount
    val path = "import/result/files/${testData.flatFile.id}/select-namespace"
    performProjectAuthPut(path, mapOf("namespace" to "web")).andIsOk

    executeInNewTransaction {
      val file =
        importService.findFile(projectId = project.id, authorId = userAccount!!.id, testData.flatFile.id)!!
      file.keys
        .all { it.shouldBeImported }
        .assert
        .isEqualTo(true)
    }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `it marks keys missing in selected namespace as not importable when createNewKeys is disabled`() {
    val testData = ImportNamespaceSelectionTestData()
    testDataService.saveTestData(testData.root)
    projectSupplier = { testData.project }
    userAccount = testData.userAccount
    val path = "import/result/files/${testData.webFile.id}/select-namespace"
    performProjectAuthPut(path, mapOf("namespace" to null)).andIsOk

    executeInNewTransaction {
      val file =
        importService.findFile(projectId = project.id, authorId = userAccount!!.id, testData.webFile.id)!!
      file.keys
        .any { it.shouldBeImported }
        .assert
        .isEqualTo(false)
    }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `returns all namespaces`() {
    val testData = ImportNamespacesTestData()
    testDataService.saveTestData(testData.root)
    projectSupplier = { testData.project }
    userAccount = testData.userAccount
    performProjectAuthGet("import/all-namespaces").andIsOk.andAssertThatJson {
      node("_embedded.namespaces") {
        node("[0].name").isEqualTo("existing-namespace")
        node("[1].name").isEqualTo("existing-namespace2")
        node("[2].name").isEqualTo("homepage")
      }
    }
  }

  @Test
  fun `it selects same language for different namespaces`() {
    val testData = ImportTestData()
    // assign the existing french to the import french
    testData.importFrench.existingLanguage = testData.french
    val nsData = testData.addFilesWithNamespaces()
    nsData.importFrenchInNs.existingLanguage = null
    testDataService.saveTestData(testData.root)
    val user =
      testData.root.data.userAccounts[0]
        .self
    val projectId = testData.project.id
    loginAsUser(user.username)
    // try to assign with another french but in different namespace
    val path =
      "/v2/projects/$projectId/import/result/languages/${nsData.importFrenchInNs.id}/" +
        "select-existing/${testData.french.id}"
    performAuthPut(path, null).andIsOk
    assertThat(importService.findLanguage(testData.importFrench.id)?.existingLanguage)
      .isEqualTo(testData.french)
  }

  @Test
  fun `conflicts are refreshed when changing namespace`() {
    val testData = ImportTestData()
    // assign the existing french to the import french
    testData.importFrench.existingLanguage = testData.french
    val nsData = testData.addFilesWithNamespaces()
    nsData.importFrenchInNs.existingLanguage = null
    testDataService.saveTestData(testData.root)
    val user =
      testData.root.data.userAccounts[0]
        .self
    val projectId = testData.project.id
    loginAsUser(user.username)
    // try to assign with another french but in different namespace
    val path =
      "/v2/projects/$projectId/import/result/languages/${nsData.importFrenchInNs.id}/" +
        "select-existing/${testData.french.id}"
    performAuthPut(path, null).andIsOk
    assertThat(importService.findLanguage(testData.importFrench.id)?.existingLanguage)
      .isEqualTo(testData.french)
  }

  @Test
  fun `it does not select language the user cannot view`() {
    val testData = ImportTestData()
    val user = testData.useViewEnOnlyUser()
    testDataService.saveTestData(testData.root)
    loginAsUser(user.username)
    val path =
      "/v2/projects/${testData.project.id}/import/result/languages/${testData.importEnglish.id}/" +
        "select-existing/${testData.french.id}"
    performAuthPut(path, null).andIsForbidden.andHasErrorMessage(Message.LANGUAGE_NOT_PERMITTED)
    assertThat(importService.findLanguage(testData.importEnglish.id)?.existingLanguage)
      .isEqualTo(testData.english)
  }

  @Test
  fun `it does not return translations paired with language the user cannot view`() {
    val testData = ImportTestData()
    val user = testData.useViewEnOnlyUser()
    testData.importFrench.existingLanguage = testData.french
    testDataService.saveTestData(testData.root)
    loginAsUser(user.username)
    val languagesUrl = "/v2/projects/${testData.project.id}/import/result/languages"
    performAuthGet("$languagesUrl/${testData.importEnglish.id}/translations").andIsOk
    performAuthGet("$languagesUrl/${testData.importFrench.id}/translations")
      .andIsForbidden
      .andHasErrorMessage(Message.LANGUAGE_NOT_PERMITTED)
  }

  @Test
  fun `uploaded file is paired only with language the user can view`() {
    val testData = ImportTestData()
    val user = testData.useViewEnOnlyUser()
    testDataService.saveTestData(testData.root)
    loginAsUser(user.username)
    val file = ClassPathResource("import/simple.json")
    performImport(mvc, testData.project.id, listOf("uploaded/en.json" to file, "uploaded/fr.json" to file)).andIsOk

    executeInNewTransaction {
      val uploaded =
        importService.findLanguages(testData.import).filter { it.file.name!!.startsWith("uploaded/") }
      assertThat(uploaded.associate { it.name to it.existingLanguage?.tag })
        .isEqualTo(mapOf("en" to "en", "fr" to null))
    }
  }

  @Test
  fun `it resets selected language`() {
    val testData = ImportTestData()
    testData.setAllResolved()
    testData.setAllOverride()
    testDataService.saveTestData(testData.root)
    val user =
      testData.root.data.userAccounts[0]
        .self
    val projectId = testData.project.id
    loginAsUser(user.username)
    val path = "/v2/projects/$projectId/import/result/languages/${testData.importEnglish.id}/reset-existing"
    performAuthPut(path, null).andIsOk
    assertThat(importService.findLanguage(testData.importEnglish.id)?.existingLanguage)
      .isNull()
  }
}
