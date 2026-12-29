package io.tolgee.ee.api.v2.controllers.gitIntegration

import io.tolgee.ProjectAuthControllerTest
import io.tolgee.constants.Feature
import io.tolgee.constants.Message
import io.tolgee.development.testDataBuilder.data.GitIntegrationTestData
import io.tolgee.ee.component.PublicEnabledFeaturesProvider
import io.tolgee.ee.component.gitIntegration.GitChangeListener
import io.tolgee.ee.component.gitIntegration.InMemoryGitProvider
import io.tolgee.ee.component.gitIntegration.InMemoryGitProviderConfiguration
import io.tolgee.fixtures.andAssertThatJson
import io.tolgee.fixtures.andHasErrorMessage
import io.tolgee.fixtures.andIsBadRequest
import io.tolgee.fixtures.andIsForbidden
import io.tolgee.fixtures.andIsOk
import io.tolgee.fixtures.node
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.context.annotation.Import
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.web.servlet.ResultActions
import org.springframework.web.util.UriComponentsBuilder

@Import(InMemoryGitProviderConfiguration::class)
class GitTranslationFilesControllerTest : ProjectAuthControllerTest("/v2/projects/") {
  @Autowired
  private lateinit var enabledFeaturesProvider: PublicEnabledFeaturesProvider

  @Autowired
  private lateinit var provider: InMemoryGitProvider

  @MockitoBean
  private lateinit var changeListener: GitChangeListener

  lateinit var testData: GitIntegrationTestData

  private val structured = """{"hello":"Hi","cart":{"items":"Items"}}"""

  @BeforeEach
  fun setup() {
    testData = GitIntegrationTestData()
    provider.reset()
  }

  @AfterEach
  fun cleanup() {
    testDataService.cleanTestData(testData.root)
    enabledFeaturesProvider.forceEnabled = null
    configureGitHubApp(null)
  }

  @Test
  fun `finds the place with its format and counts`() {
    saveTestData()
    seed("i18n/en.json" to structured, "i18n/cs.json" to structured, "package.json" to "{}", "src/app.ts" to "")

    get("translation-files").andIsOk.andAssertThatJson {
      node("listed").isEqualTo(true)
      node("places").isArray.hasSize(1)
      node("places[0]") {
        node("path").isEqualTo("i18n/en.json")
        node("format").isEqualTo("JSON")
        node("structureDelimiter").isEqualTo(".")
        node("foundFiles").isEqualTo(2)
        node("newFiles").isEqualTo(0)
        node("languages").isArray.containsExactly("en", "cs")
      }
    }
  }

  @Test
  fun `guesses a flat i18next file from the package file next to it`() {
    saveTestData()
    seed(
      "web/locales/en.json" to """{"hello":"Hi"}""",
      "web/locales/de.json" to """{"hello":"Hallo"}""",
      "web/package.json" to """{"dependencies":{"react-i18next":"^15.0.0"}}""",
      "package.json" to "{}",
    )

    get("translation-files").andIsOk.andAssertThatJson {
      node("places[0].path").isEqualTo("web/locales/en.json")
      node("places[0].format").isEqualTo("JSON_I18NEXT")
      node("places[0].structureDelimiter").isNull()
      node("places[0].foundFiles").isEqualTo(1)
      node("places[0].newFiles").isEqualTo(1)
    }
  }

  @Test
  fun `finds Flutter ARB files and tells their format by the extension`() {
    saveTestData()
    seed("lib/l10n/app_en.arb" to "{}", "lib/l10n/app_cs.arb" to "{}", "pubspec.yaml" to "")

    get("translation-files").andIsOk.andAssertThatJson {
      node("places").isArray.hasSize(1)
      node("places[0].path").isEqualTo("lib/l10n/app_en.arb")
      node("places[0].format").isEqualTo("FLUTTER_ARB")
      node("places[0].structureDelimiter").isNull()
      node("places[0].foundFiles").isEqualTo(2)
    }
    check("lib/l10n/app_en.arb", format = "FLUTTER_ARB").andIsOk.andAssertThatJson {
      node("status").isEqualTo("FOUND")
      node("format").isEqualTo("FLUTTER_ARB")
    }
    check("lib/l10n/app_en.arb").andIsOk.andAssertThatJson { node("status").isEqualTo("WRONG_EXTENSION") }
    get("path-suggestions", "path" to "lib/l10n/").andIsOk.andAssertThatJson {
      node("[0].path").isEqualTo("lib/l10n/app_en.arb")
    }
  }

  @Test
  fun `finds Android resources and tells Compose by its folder`() {
    saveTestData()
    seed(
      "app/src/main/res/values/strings.xml" to "<resources/>",
      "app/src/main/res/values-cs/strings.xml" to "<resources/>",
      "app/src/main/res/values/colors.xml" to "<resources/>",
      "app/src/main/AndroidManifest.xml" to "<manifest/>",
    )

    get("translation-files").andIsOk.andAssertThatJson {
      node("places").isArray.hasSize(1)
      node("places[0].path").isEqualTo("app/src/main/res/values/strings.xml")
      node("places[0].format").isEqualTo("ANDROID_XML")
      node("places[0].foundFiles").isEqualTo(2)
    }
    check("shared/src/commonMain/composeResources/values/strings.xml", format = "COMPOSE_XML")
      .andIsOk
      .andAssertThatJson { node("status").isEqualTo("NEW") }
    check("app/src/main/res/values-night/strings.xml", format = "ANDROID_XML")
      .andIsOk
      .andAssertThatJson { node("status").isEqualTo("NO_LANGUAGE") }
  }

  @Test
  fun `finds Apple strings files, and a stringsdict path stands for the same pair`() {
    saveTestData()
    seed("App/en.lproj/Localizable.strings" to "", "App/cs.lproj/Localizable.strings" to "")

    get("translation-files").andIsOk.andAssertThatJson {
      node("places").isArray.hasSize(1)
      node("places[0].path").isEqualTo("App/en.lproj/Localizable.strings")
      node("places[0].format").isEqualTo("APPLE_STRINGS_STRINGSDICT")
      node("places[0].foundFiles").isEqualTo(2)
    }
    check("App/en.lproj/Localizable.stringsdict", format = "APPLE_STRINGS_STRINGSDICT")
      .andIsOk
      .andAssertThatJson {
        node("status").isEqualTo("FOUND")
        node("foundFiles").isEqualTo(2)
      }
  }

  @Test
  fun `finds Apple files that have only plurals`() {
    saveTestData()
    seed("App/en.lproj/Localizable.stringsdict" to "", "App/cs.lproj/Localizable.stringsdict" to "")

    get("translation-files").andIsOk.andAssertThatJson {
      node("places").isArray.hasSize(1)
      node("places[0].path").isEqualTo("App/en.lproj/Localizable.strings")
      node("places[0].foundFiles").isEqualTo(2)
    }
  }

  @Test
  fun `finds a String Catalog, whose path has no language`() {
    saveTestData()
    seed("App/Localizable.xcstrings" to "{}")

    get("translation-files").andIsOk.andAssertThatJson {
      node("places[0].path").isEqualTo("App/Localizable.xcstrings")
      node("places[0].format").isEqualTo("APPLE_XCSTRINGS")
      node("places[0].foundFiles").isEqualTo(1)
      node("places[0].newFiles").isEqualTo(0)
    }
    check("App/Other.xcstrings", format = "APPLE_XCSTRINGS").andIsOk.andAssertThatJson {
      node("status").isEqualTo("NEW")
      node("newFiles").isEqualTo(1)
    }
  }

  @Test
  fun `finds nothing in a repository without translation files`() {
    saveTestData()
    seed("README.md" to "readme", "package.json" to "{}")

    get("translation-files").andIsOk.andAssertThatJson {
      node("listed").isEqualTo(true)
      node("places").isArray.isEmpty()
      node("defaultPath").isEqualTo("i18n/en.json")
    }
  }

  @Test
  fun `starts with a folder in a project with more than one namespace`() {
    testData.addNamespacedKey()
    saveTestData()
    seed("README.md" to "readme")

    get("translation-files").andIsOk.andAssertThatJson { node("defaultPath").isEqualTo("i18n/") }
  }

  @Test
  fun `a cut list of files is not searched`() {
    saveTestData()
    seed("i18n/en.json" to structured, "i18n/cs.json" to structured)
    provider.cutFileLists = true

    get("translation-files").andIsOk.andAssertThatJson {
      node("listed").isEqualTo(false)
      node("places").isArray.isEmpty()
    }
    check("i18n/en.json").andIsOk.andAssertThatJson { node("status").isEqualTo("CANNOT_LIST") }
    get("path-suggestions", "path" to "i").andIsOk.andAssertThatJson { isArray.isEmpty() }
  }

  @Test
  fun `a repository that cannot be reached is not an error`() {
    saveTestData()
    provider.unreachableRepositories.add("tolgee/app")

    get("translation-files").andIsOk.andAssertThatJson { node("listed").isEqualTo(false) }
    check("i18n/en.json").andIsOk.andAssertThatJson { node("status").isEqualTo("CANNOT_LIST") }
  }

  @Test
  fun `a missing branch is not an error`() {
    saveTestData()

    get("translation-files").andIsOk.andAssertThatJson { node("listed").isEqualTo(false) }
  }

  @Test
  fun `the check finds the files of a typed file`() {
    saveTestData()
    seed("i18n/en.json" to """{"hello":"Hi"}""", "i18n/de.json" to "{}")

    check("i18n/de.json").andIsOk.andAssertThatJson {
      node("status").isEqualTo("FOUND")
      node("foundFiles").isEqualTo(1)
      node("newFiles").isEqualTo(1)
      node("exampleFileName").isEqualTo("en.json")
      node("format").isEqualTo("JSON")
      node("structureDelimiter").isNull()
    }
  }

  @Test
  fun `the check of a folder without files says what the first push creates`() {
    saveTestData()
    seed("README.md" to "readme")

    check("src/locales/").andIsOk.andAssertThatJson {
      node("status").isEqualTo("NEW")
      node("foundFiles").isEqualTo(0)
      node("newFiles").isEqualTo(2)
      node("exampleFileName").isEqualTo("en.json")
      node("format").isNull()
    }
  }

  @Test
  fun `the check tells files with other names`() {
    saveTestData()
    seed("i18n/en-US.json" to "{}", "i18n/cs-CZ.json" to "{}")

    check("i18n/en-US.json").andIsOk.andAssertThatJson {
      node("status").isEqualTo("OTHER_NAMES")
      node("newFiles").isEqualTo(2)
      node("exampleFileName").isEqualTo("en.json")
      node("otherFileName").isEqualTo("en-US.json")
    }
  }

  @Test
  fun `the check names what is wrong with a path`() {
    saveTestData()
    seed("README.md" to "readme")

    mapOf(
      " " to "EMPTY",
      "i18n/all.json" to "NO_LANGUAGE",
      "cs/en.json" to "AMBIGUOUS",
      "../en.json" to "INVALID",
      "i18n/en.yml" to "WRONG_EXTENSION",
    ).forEach { (path, status) ->
      check(path).andIsOk.andAssertThatJson { node("status").isEqualTo(status) }
    }
  }

  @Test
  fun `the check asks for a namespace in a project with more than one`() {
    testData.addNamespacedKey()
    saveTestData()
    seed("README.md" to "readme")

    check("i18n/en.json").andIsOk.andAssertThatJson { node("status").isEqualTo("NEEDS_NAMESPACE") }
    check("i18n/").andIsOk.andAssertThatJson {
      node("status").isEqualTo("NEW")
      node("newFiles").isEqualTo(4)
    }
  }

  @Test
  fun `an offered place passes the check and is found`() {
    testData.addNamespacedKey()
    saveTestData()
    seed("i18n/en.json" to "{}", "i18n/common/en.json" to "{}", "i18n/common/cs.json" to "{}")
    var offered = ""

    get("translation-files").andIsOk.andAssertThatJson {
      node("places").isArray.hasSize(1)
      node("places[0].path").isString.satisfies({ offered = it })
    }

    check(offered).andIsOk.andAssertThatJson {
      node("status").isEqualTo("FOUND")
      node("foundFiles").isEqualTo(3)
      node("newFiles").isEqualTo(1)
    }
  }

  @Test
  fun `a new commit is seen at once`() {
    saveTestData()
    seed("README.md" to "readme")
    check("i18n/en.json").andIsOk.andAssertThatJson { node("status").isEqualTo("NEW") }

    seed("i18n/en.json" to "{}")

    check("i18n/en.json").andIsOk.andAssertThatJson { node("status").isEqualTo("FOUND") }
  }

  @Test
  fun `suggests folders and one file per place`() {
    saveTestData()
    seed("i18n/en.json" to "{}", "i18n/cs.json" to "{}", "i18n/emails/en.json" to "{}", "src/app.ts" to "")

    get("path-suggestions", "path" to "i18n/").andIsOk.andAssertThatJson {
      isArray.hasSize(2)
      node("[0].path").isEqualTo("i18n/en.json")
      node("[0].folder").isEqualTo(false)
      node("[0].languageCount").isEqualTo(2)
      node("[1].path").isEqualTo("i18n/emails/")
      node("[1].folder").isEqualTo(true)
    }
  }

  @Test
  fun `refuses a repository outside the organization's list`() {
    saveTestData()
    val foreign = testData.foreignAvailableRepository.self.repositoryId

    get(
      "translation-files",
      repositoryId = foreign,
    ).andIsBadRequest.andHasErrorMessage(Message.GIT_REPOSITORY_NOT_ALLOWED)
    check("i18n/en.json", repositoryId = foreign).andIsBadRequest.andHasErrorMessage(Message.GIT_REPOSITORY_NOT_ALLOWED)
    get("path-suggestions", "path" to "i", repositoryId = foreign)
      .andIsBadRequest
      .andHasErrorMessage(Message.GIT_REPOSITORY_NOT_ALLOWED)
  }

  @Test
  fun `needs the permission to manage Git`() {
    saveTestData()
    loginAsUser(testData.translator)

    performAuthGet(url("translation-files", emptyMap(), 1001)).andIsForbidden
    performAuthGet(url("path-check", mapOf("path" to "i18n/en.json", "format" to "JSON"), 1001)).andIsForbidden
    performAuthGet(url("path-suggestions", mapOf("path" to "i"), 1001)).andIsForbidden
  }

  private fun saveTestData() {
    testDataService.saveTestData(testData.root)
    loginAsUser(testData.user)
    enabledFeaturesProvider.forceEnabled = setOf(Feature.GIT_INTEGRATION)
    configureGitHubApp("set")
  }

  private fun seed(vararg files: Pair<String, String>) {
    provider.seedBranch("tolgee/app", "main", files.toMap())
  }

  private fun check(
    path: String,
    repositoryId: Long = 1001,
    format: String = "JSON",
  ) = get("path-check", "path" to path, "format" to format, repositoryId = repositoryId)

  private fun get(
    endpoint: String,
    vararg query: Pair<String, String>,
    repositoryId: Long = 1001,
  ): ResultActions = performAuthGet(url(endpoint, query.toMap(), repositoryId))

  private fun url(
    endpoint: String,
    query: Map<String, String>,
    repositoryId: Long,
  ): String {
    val builder =
      UriComponentsBuilder
        .fromPath("/v2/projects/${testData.project.id}/git-integration/available-repositories/$repositoryId/$endpoint")
        .queryParam("branch", "main")
    query.forEach { (name, value) -> builder.queryParam(name, "{$name}") }
    return builder.buildAndExpand(query).toUriString()
  }

  private fun configureGitHubApp(prefix: String?) {
    val github = tolgeeProperties.git.github
    github.appId = prefix?.let { "$it-app-id" }
    github.appSlug = prefix?.let { "$it-app-slug" }
    github.privateKey = prefix?.let { "$it-private-key" }
    github.clientId = prefix?.let { "$it-client-id" }
    github.clientSecret = prefix?.let { "$it-client-secret" }
  }
}
