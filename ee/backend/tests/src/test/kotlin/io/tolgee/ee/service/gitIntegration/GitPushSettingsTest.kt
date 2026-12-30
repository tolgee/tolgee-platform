package io.tolgee.ee.service.gitIntegration

import io.tolgee.AbstractSpringTest
import io.tolgee.constants.Message
import io.tolgee.development.testDataBuilder.data.GitIntegrationTestData
import io.tolgee.dtos.request.GitRepositoryConnectionSettingsRequest
import io.tolgee.ee.component.gitIntegration.GitChangeListener
import io.tolgee.ee.component.gitIntegration.InMemoryGitProvider
import io.tolgee.ee.component.gitIntegration.InMemoryGitProviderConfiguration
import io.tolgee.exceptions.NotFoundException
import io.tolgee.model.gitIntegration.GitPushKeys
import io.tolgee.model.gitIntegration.GitPushSchedule
import io.tolgee.testing.assert
import net.javacrumbs.jsonunit.assertj.assertThatJson
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.annotation.Import
import org.springframework.test.context.bean.override.mockito.MockitoBean

@SpringBootTest
@Import(InMemoryGitProviderConfiguration::class)
class GitPushSettingsTest : AbstractSpringTest() {
  /** Saving the test data is a change too; the listener would mark the branch at a time of its own. */
  @MockitoBean
  lateinit var changeListener: GitChangeListener

  @Autowired
  lateinit var gitPushService: GitPushService

  @Autowired
  lateinit var provider: InMemoryGitProvider

  @Autowired
  lateinit var connectionService: GitRepositoryConnectionService

  lateinit var testData: GitIntegrationTestData

  private val repository = "tolgee/app"
  private val pushed get() = provider.tip(repository, "tolgee/${testData.project.id}/main")!!.files

  @BeforeEach
  fun setup() {
    testData = GitIntegrationTestData()
    provider.reset()
  }

  @AfterEach
  fun cleanup() {
    testDataService.cleanTestData(testData.root)
  }

  @Test
  fun `only the chosen languages are pushed`() {
    testData.setLanguages("cs")
    save("README.md" to "readme")

    push()

    pushed.keys.assert.containsExactlyInAnyOrder("README.md", "i18n/cs.json")
  }

  @Test
  fun `a Flutter ARB file is patched in place and a missing one is created`() {
    testData.setFlutterArb()
    val english = "{\n  \"@@locale\": \"en\",\n  \"hello\": \"Hi\",\n  \"mine\": \"Mine\"\n}\n"
    save("lib/l10n/app_en.arb" to english)

    val mapping = push()

    pushed["lib/l10n/app_en.arb"].assert.isEqualTo(
      "{\n  \"@@locale\": \"en\",\n  \"hello\": \"Hello\",\n  \"mine\": \"Mine\",\n  \"cart.items\": \"Items\"\n}\n",
    )
    assertThatJson(pushed["lib/l10n/app_cs.arb"]!!) {
      node("@@locale").isEqualTo("cs")
      node("hello").isEqualTo("Ahoj")
    }
    mapping.lastError.assert.isNull()
  }

  @Test
  fun `Android resources are written whole, the base language to the plain values folder`() {
    testData.setAndroidXml()
    val english =
      "<resources>\n    <string name=\"hello\">Hi</string>\n    <bool name=\"mine\">true</bool>\n</resources>\n"
    save("app/src/main/res/values/strings.xml" to english)

    val mapping = push()

    pushed.keys.assert.contains("app/src/main/res/values/strings.xml", "app/src/main/res/values-cs/strings.xml")
    pushed.keys.assert.doesNotContain("app/src/main/res/values-en/strings.xml")
    pushed["app/src/main/res/values/strings.xml"]
      .assert
      .contains("<string name=\"hello\">Hello</string>")
      .endsWith("  <bool name=\"mine\">true</bool>\n</resources>\n")
    pushed["app/src/main/res/values-cs/strings.xml"].assert.contains(">Ahoj<").doesNotContain("mine")
    mapping.lastError.assert.isNull()
  }

  @Test
  fun `Apple strings are written whole, and a key that became a plural leaves the strings file`() {
    testData.addI18nextPlural()
    testData.setAppleStrings()
    save("ios/en.lproj/Localizable.strings" to "\"hello\" = \"Hi\";\n\"item\" = \"%d items\";\n\"mine\" = \"Mine\";\n")

    val mapping = push()

    pushed["ios/en.lproj/Localizable.strings"]
      .assert
      .contains("\"hello\" = \"Hello\";")
      .endsWith("\"mine\" = \"Mine\";\n\n")
      .doesNotContain("\"item\"")
    pushed["ios/en.lproj/Localizable.stringsdict"].assert.contains("<key>item</key>")
    pushed.keys.assert.contains("ios/cs.lproj/Localizable.strings", "ios/cs.lproj/Localizable.stringsdict")
    mapping.lastError.assert.isNull()
  }

  @Test
  fun `with existing keys only, an Apple key that became a plural moves to the stringsdict file`() {
    testData.addI18nextPlural()
    testData.setAppleStrings()
    testData.setExistingKeysOnly()
    testData.projectBuilder.addKey("not.in.repository").addTranslation("en", "New")
    save("ios/en.lproj/Localizable.strings" to "\"hello\" = \"Hi\";\n\"item\" = \"%d items\";\n")

    push()

    pushed["ios/en.lproj/Localizable.stringsdict"].assert.contains("<key>item</key>")
    pushed["ios/en.lproj/Localizable.strings"]
      .assert
      .contains("\"hello\" = \"Hello\";")
      .doesNotContain("\"item\"")
      .doesNotContain("not.in.repository")
  }

  @Test
  fun `a String Catalog keeps the keys, the languages and the fields it is not given`() {
    testData.setXcstrings()
    testData.setLanguages("en")
    save(
      "App/Localizable.xcstrings" to
        """{"sourceLanguage":"en","strings":{"hello":{"extractionState":"manual","localizations":{"de":{"stringUnit":{"state":"translated","value":"Hallo"}},"en":{"stringUnit":{"state":"translated","value":"Hi"}}}},"mine":{}},"version":"1.0"}""",
    )

    val mapping = push()

    val catalog = pushed["App/Localizable.xcstrings"]!!
    assertThatJson(catalog) {
      node("strings.hello.extractionState").isEqualTo("manual")
      node("strings.hello.localizations.de.stringUnit.value").isEqualTo("Hallo")
      node("strings.hello.localizations.en.stringUnit.value").isEqualTo("Hello")
      node("strings.mine").isEqualTo("{}")
    }
    catalog.assert
      .startsWith(
        "{\n  \"sourceLanguage\" : \"en\",\n  \"strings\" : {\n",
      ).endsWith("\n  \"version\" : \"1.0\"\n}")
    pushed.keys
      .filter { it.startsWith("App/") }
      .assert
      .containsExactly("App/Localizable.xcstrings")
    mapping.lastError.assert.isNull()
  }

  @Test
  fun `a key the base language file does not have is skipped in every language`() {
    testData.setExistingKeysOnly()
    save("i18n/en.json" to """{"hello":"Hi"}""")

    push()

    assertThatJson(pushed["i18n/en.json"]!!).isEqualTo("""{"hello":"Hello"}""")
    assertThatJson(pushed["i18n/cs.json"]!!).isEqualTo("""{"hello":"Ahoj"}""")
  }

  @Test
  fun `a key of the base language file is added where another language lacks it`() {
    testData.setExistingKeysOnly()
    save(
      "i18n/en.json" to """{"hello":"Hello","cart":{"items":"Items"}}""",
      "i18n/cs.json" to """{"hello":"Ahoj"}""",
    )

    push()

    assertThatJson(pushed["i18n/cs.json"]!!).isEqualTo("""{"hello":"Ahoj","cart":{"items":"Položky"}}""")
  }

  @Test
  fun `nothing is pushed while the repository has no base language file`() {
    testData.setExistingKeysOnly()
    save("i18n/cs.json" to """{"hello":"x"}""")

    val mapping = push()

    provider.pushedCommits.assert.isEmpty()
    provider.pullRequests.assert.isEmpty()
    mapping.lastError.assert.isNull()
  }

  @Test
  fun `the base language file decides for each namespace`() {
    testData.setExistingKeysOnly()
    testData.setNamespaceFolders()
    testData.addNamespacedKey()
    save("i18n/en.json" to """{"hello":"Hi"}""")

    push()

    pushed.keys.assert.containsExactlyInAnyOrder("i18n/en.json", "i18n/cs.json")
  }

  @Test
  fun `a namespace that leads out of the folder of the files stops the push`() {
    testData.connection.self.fileStructureTemplate = "{languageTag}/{namespace}.json"
    testData.projectBuilder.addKey("../package", "scripts.postinstall").addTranslation("en", "evil")
    save("package.json" to """{"name":"app"}""")

    val result = push()

    result.lastError.assert.isEqualTo(Message.GIT_FILE_PATH_INVALID)
    result.lastErrorDetail.assert.isEqualTo("../package")
    provider
      .tip(repository, "main")!!
      .files["package.json"]
      .assert
      .isEqualTo("""{"name":"app"}""")
    provider.tip(repository, "tolgee/${testData.project.id}/main").assert.isNull()
  }

  @Test
  fun `a language tag that leads out of the folder of the files stops the push`() {
    testData.connection.self.fileStructureTemplate = "{namespace}/{languageTag}.json"
    testData.addLanguageWithPathInTag()
    save("package.json" to """{"name":"app"}""")

    val result = push()

    result.lastError.assert.isEqualTo(Message.GIT_FILE_PATH_INVALID)
    result.lastErrorDetail.assert.isEqualTo(GitIntegrationTestData.PATH_LANGUAGE_TAG)
    provider
      .tip(repository, "main")!!
      .files["package.json"]
      .assert
      .isEqualTo("""{"name":"app"}""")
    provider.tip(repository, "tolgee/${testData.project.id}/main").assert.isNull()
  }

  @Test
  fun `a language tag is not checked when no file path holds it`() {
    testData.setXcstrings()
    testData.addLanguageWithPathInTag()
    save()

    val result = push()

    result.lastError.assert.isNull()
    pushed.keys.assert.containsExactly("App/Localizable.xcstrings")
  }

  @Test
  fun `a namespace that only another Tolgee branch has does not stop the push`() {
    testData.setNamespaceFolders()
    testData.addPathNamespaceOnFeatureBranch()
    save()

    val result = push()

    result.lastError.assert.isNull()
    pushed.keys.assert.doesNotContain("package/en.json")
  }

  @Test
  fun `an unreadable base language file stops the push`() {
    testData.setExistingKeysOnly()
    save("i18n/en.json" to "{")

    val result = push()

    result.lastError.assert.isEqualTo(Message.GIT_REPOSITORY_FILE_INVALID)
    result.lastErrorDetail.assert.isEqualTo("i18n/en.json")
    provider.tip(repository, "tolgee/${testData.project.id}/main").assert.isNull()
  }

  @Test
  fun `an unreadable companion of the base language file stops the push`() {
    testData.setAppleStrings()
    testData.setExistingKeysOnly()
    save(
      "ios/en.lproj/Localizable.strings" to "\"hello\" = \"Hi\";\n",
      "ios/en.lproj/Localizable.stringsdict" to "not a property list",
    )

    val result = push()

    result.lastError.assert.isEqualTo(Message.GIT_REPOSITORY_FILE_INVALID)
    result.lastErrorDetail.assert.isEqualTo("ios/en.lproj/Localizable.stringsdict")
    provider.tip(repository, "tolgee/${testData.project.id}/main").assert.isNull()
  }

  @Test
  fun `a deleted key is listed even when another namespace has a key of the same name`() {
    testData.addTitleDeletedInOneNamespace()
    save(
      "i18n/en.json" to """{"title":"Title"}""",
      "i18n/common/en.json" to """{"title":"Common title","subtitle":"Old"}""",
    )

    push()

    provider.pullRequests
      .last()
      .body.assert
      .contains("- `title`")
  }

  @Test
  fun `a plural key keeps the forms the base language does not have`() {
    testData.setExistingKeysOnly()
    testData.addI18nextPlural()
    save("i18n/en.json" to """{"item_one":"1","item_other":"n"}""")

    push()

    assertThatJson(
      pushed["i18n/cs.json"]!!,
    ).isObject.containsOnlyKeys("item_one", "item_few", "item_many", "item_other")
    assertThatJson(pushed["i18n/en.json"]!!).isObject.containsOnlyKeys("item_one", "item_other")
  }

  @Test
  fun `the preview shows what a push of existing keys writes`() {
    testData.setExistingKeysOnly()
    save("i18n/en.json" to """{"hello":"Hi"}""")

    val files = gitPushService.preview(testData.branchMapping.self.id)

    files.map { it.path }.assert.containsExactly("i18n/cs.json", "i18n/en.json")
    assertThatJson(files.first().after).isEqualTo("""{"hello":"Ahoj"}""")
  }

  @Test
  fun `a language taken out by an edit leaves the open pull request, also after the target moved`() {
    save("README.md" to "readme")
    push()
    provider.commitByPerson(repository, "main", mapOf("README.md" to "changed"))

    edit { languages = setOf("en") }
    push()

    pushed.keys.assert.containsExactlyInAnyOrder("README.md", "i18n/en.json")
  }

  @Test
  fun `turning on existing keys keeps the open pull request that brings the base language file`() {
    save("README.md" to "readme")
    push()

    edit { pushKeys = GitPushKeys.EXISTING }
    val mapping = push()

    provider.pullRequests
      .single()
      .open.assert
      .isTrue()
    mapping.pullRequestNumber.assert.isNotNull()
    mapping.pendingSince.assert.isNotNull()
  }

  @Test
  fun `a connection of another project is not found`() {
    testData.addConnectionOfOtherOrganization()
    save()
    val foreign = testData.connectionOfOtherOrganization.self.id

    assertThrows<NotFoundException> { connectionService.update(testData.project.id, foreign, settings()) }
  }

  private fun edit(change: GitRepositoryConnectionSettingsRequest.() -> Unit) {
    connectionService.update(testData.project.id, testData.connection.self.id, settings().apply(change))
  }

  private fun settings() =
    GitRepositoryConnectionSettingsRequest().apply {
      path = "i18n/en.json"
      commitMessage = "i18n: update translations"
      pushSchedule = GitPushSchedule.MANUAL
    }

  private fun save(vararg files: Pair<String, String>) {
    testDataService.saveTestData(testData.root)
    provider.seedBranch(repository, "main", files.toMap())
  }

  private fun push() = gitPushService.push(testData.branchMapping.self.id)
}
