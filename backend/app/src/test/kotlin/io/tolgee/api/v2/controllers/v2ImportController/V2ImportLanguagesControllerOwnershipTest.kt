package io.tolgee.api.v2.controllers.v2ImportController

import io.tolgee.development.testDataBuilder.data.dataImport.ImportTestData
import io.tolgee.fixtures.andIsNotFound
import io.tolgee.fixtures.andIsOk
import io.tolgee.model.UserAccount
import io.tolgee.testing.AuthorizedControllerTest
import io.tolgee.testing.assertions.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertAll

class V2ImportLanguagesControllerOwnershipTest : AuthorizedControllerTest() {
  @Test
  fun `project member cannot access import of other user`() {
    val testData = ImportTestData()
    val member = testData.addViewOnlyMember()
    testDataService.saveTestData(testData.root)

    assertImportNotAccessibleBy(member, testData)
  }

  @Test
  fun `non-member cannot access import of other user on public project`() {
    val testData = ImportTestData()
    val nonMember = testData.makeProjectPublicAndAddNonMember()
    testDataService.saveTestData(testData.root)

    loginAsUser(nonMember.username)
    performAuthGet("/v2/projects/${testData.project.id}/translations").andIsOk
    assertImportNotAccessibleBy(nonMember, testData)
  }

  private fun assertImportNotAccessibleBy(
    user: UserAccount,
    testData: ImportTestData,
  ) {
    loginAsUser(user.username)
    val url = "/v2/projects/${testData.project.id}/import/result/languages/${testData.importEnglish.id}"
    val translationUrl = "$url/translations/${testData.translationWithConflict.id}"

    assertAll(
      { performAuthGet(url).andIsNotFound },
      { performAuthGet("$url/translations").andIsNotFound },
      { performAuthPut("$translationUrl/resolve/set-override", null).andIsNotFound },
      { performAuthPut("$translationUrl/resolve/set-keep-existing", null).andIsNotFound },
      { performAuthPut("$url/resolve-all/set-override", null).andIsNotFound },
      { performAuthPut("$url/resolve-all/set-keep-existing", null).andIsNotFound },
      { performAuthPut("$url/select-existing/${testData.french.id}", null).andIsNotFound },
      { performAuthPut("$url/reset-existing", null).andIsNotFound },
      { performAuthDelete(url, null).andIsNotFound },
    )

    assertThat(importService.findLanguage(testData.importEnglish.id)?.existingLanguage).isEqualTo(testData.english)
    assertThat(importService.findTranslation(testData.translationWithConflict.id)?.resolved).isFalse
  }
}
