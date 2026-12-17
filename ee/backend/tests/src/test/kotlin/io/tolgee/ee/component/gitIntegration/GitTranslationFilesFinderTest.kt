package io.tolgee.ee.component.gitIntegration

import io.tolgee.testing.assert
import org.junit.jupiter.api.Test

class GitTranslationFilesFinderTest {
  private val plain = GitFilesProject(listOf("en", "cs", "pt-BR", "zh-CN"), "en", listOf(""))
  private val namespaced = GitFilesProject(listOf("en", "cs"), "en", listOf("", "common", "errors"))

  @Test
  fun `the language is the file name`() {
    template("locales/en.json").assert.isEqualTo("locales/{languageTag}.json")
  }

  @Test
  fun `a file at the root`() {
    template("en.json").assert.isEqualTo("{languageTag}.json")
  }

  @Test
  fun `the language is inside the file name`() {
    template("locales/messages_en.json").assert.isEqualTo("locales/messages_{languageTag}.json")
    template("main-cs.json").assert.isEqualTo("main-{languageTag}.json")
    template("src/en.i18n.json").assert.isEqualTo("src/{languageTag}.i18n.json")
  }

  @Test
  fun `a folder per language keeps the file name`() {
    template("locales/en/common.json").assert.isEqualTo("locales/{languageTag}/common.json")
  }

  @Test
  fun `a folder per language gets the namespace in a project that needs namespaces`() {
    template("locales/en/common.json", namespaced).assert.isEqualTo("locales/{languageTag}/{namespace}.{extension}")
  }

  @Test
  fun `a folder per namespace`() {
    template("i18n/common/en.json", namespaced).assert.isEqualTo("i18n/{namespace}/{languageTag}.json")
  }

  @Test
  fun `a folder that is not a namespace stays`() {
    read("i18n/web/en.json", namespaced).problem.assert.isEqualTo(GitPathProblem.NEEDS_NAMESPACE)
  }

  @Test
  fun `a project tag is found in any spelling`() {
    template("i18n/pt-br.json").assert.isEqualTo("i18n/{languageTag}.json")
    template("i18n/zh_CN.json").assert.isEqualTo("i18n/{snakeLanguageTag}.json")
    template("i18n/messages_pt_BR.json").assert.isEqualTo("i18n/messages_{snakeLanguageTag}.json")
  }

  @Test
  fun `a name that looks like a language is found`() {
    template("i18n/de.json").assert.isEqualTo("i18n/{languageTag}.json")
    template("i18n/fr-CA.json").assert.isEqualTo("i18n/{languageTag}.json")
    template("i18n/sr-Latn-RS.json").assert.isEqualTo("i18n/{languageTag}.json")
  }

  @Test
  fun `a three letter code is a language only as a project tag`() {
    read("i18n/deu.json").problem.assert.isEqualTo(GitPathProblem.NO_LANGUAGE)
    val project = GitFilesProject(listOf("deu"), "deu", listOf(""))
    template("i18n/deu.json", project).assert.isEqualTo("i18n/{languageTag}.json")
  }

  @Test
  fun `a project language wins over a name that only looks like one`() {
    template("src/io/en.json").assert.isEqualTo("src/io/{languageTag}.json")
  }

  @Test
  fun `the file name wins over a folder that only looks like a language`() {
    template("ee/i18n/en-US.json").assert.isEqualTo("ee/i18n/{languageTag}.json")
    template("src/ts/fr.json").assert.isEqualTo("src/ts/{languageTag}.json")
  }

  @Test
  fun `a folder named like a language of the project is that language`() {
    template("locales/en").assert.isEqualTo("locales/{languageTag}.json")
    template("locales/pt_BR/").assert.isEqualTo("locales/{snakeLanguageTag}.json")
    template("locales/en/", namespaced).assert.isEqualTo("locales/{languageTag}/{namespace}.{extension}")
  }

  @Test
  fun `a typed folder under a folder that looks like a language is a folder`() {
    template("src/ts/locales/").assert.isEqualTo("src/ts/locales/{languageTag}.json")
    template("cs/locales").assert.isEqualTo("cs/locales/{languageTag}.json")
    template("src/io/", namespaced).assert.isEqualTo("src/io/{namespace}/{languageTag}.json")
  }

  @Test
  fun `a file with another extension is refused`() {
    read("i18n/en.yml").problem.assert.isEqualTo(GitPathProblem.WRONG_EXTENSION)
  }

  @Test
  fun `a path with a control character is invalid`() {
    read("i18n/en\u0000.json").problem.assert.isEqualTo(GitPathProblem.INVALID)
  }

  @Test
  fun `two languages are ambiguous`() {
    read(
      "es/en.json",
      GitFilesProject(listOf("en", "es"), "en", listOf("")),
    ).problem.assert.isEqualTo(GitPathProblem.AMBIGUOUS)
  }

  @Test
  fun `the same language twice is replaced twice`() {
    template("locales/en/en.json").assert.isEqualTo("locales/{languageTag}/{languageTag}.json")
  }

  @Test
  fun `a folder gets a file per language`() {
    template("i18n/").assert.isEqualTo("i18n/{languageTag}.json")
    template("src/locales").assert.isEqualTo("src/locales/{languageTag}.json")
  }

  @Test
  fun `a folder gets a folder per namespace in a project that needs namespaces`() {
    template("i18n/", namespaced).assert.isEqualTo("i18n/{namespace}/{languageTag}.json")
  }

  @Test
  fun `a path with a placeholder is taken as typed`() {
    template("a/{namespace}/x-{languageTag}.json").assert.isEqualTo("a/{namespace}/x-{languageTag}.json")
    template(
      "res/values-{androidLanguageTag}/strings.json",
    ).assert.isEqualTo("res/values-{androidLanguageTag}/strings.json")
  }

  @Test
  fun `a pattern without a language placeholder is invalid`() {
    read("i18n/{namespace}.json").problem.assert.isEqualTo(GitPathProblem.INVALID)
  }

  @Test
  fun `a pattern without the namespace is refused in a project that needs namespaces`() {
    read("i18n/{languageTag}.json", namespaced).problem.assert.isEqualTo(GitPathProblem.NEEDS_NAMESPACE)
    read("i18n/en.json", namespaced).problem.assert.isEqualTo(GitPathProblem.NEEDS_NAMESPACE)
  }

  @Test
  fun `a file without a language has no language`() {
    read("i18n/translations.json").problem.assert.isEqualTo(GitPathProblem.NO_LANGUAGE)
  }

  @Test
  fun `an empty path is empty`() {
    read("  ").problem.assert.isEqualTo(GitPathProblem.EMPTY)
  }

  @Test
  fun `a path that leaves its folder is invalid`() {
    read("/i18n/en.json").problem.assert.isEqualTo(GitPathProblem.INVALID)
    read("../i18n/en.json").problem.assert.isEqualTo(GitPathProblem.INVALID)
    read("i18n\\en.json").problem.assert.isEqualTo(GitPathProblem.INVALID)
    read("a".repeat(250) + "/en.json").problem.assert.isEqualTo(GitPathProblem.INVALID)
  }

  @Test
  fun `files of one pattern form one place`() {
    val places = places("locales/en.json", "locales/cs.json", "package.json", "tsconfig.json")
    places.map { it.template }.assert.containsExactly("locales/{languageTag}.json")
    places
      .single()
      .examplePath.assert
      .isEqualTo("locales/en.json")
  }

  @Test
  fun `Android keeps a language in a values folder, and the base language in the plain one`() {
    val template = "app/src/main/res/values-{androidLanguageTag}/strings.xml"

    android("app/src/main/res/values/strings.xml").let {
      it.template.assert.isEqualTo(template)
      it.language.assert.isEqualTo("en")
    }
    android("app/src/main/res/values-pt-rBR/strings.xml").let {
      it.template.assert.isEqualTo(template)
      it.language.assert.isEqualTo("pt-br")
    }
    android("app/src/main/res/values-night/strings.xml").problem.assert.isEqualTo(GitPathProblem.NO_LANGUAGE)
    android("app/src/main/res/").template.assert.isEqualTo(template)
    android("app/src/main/res/values-cs/").template.assert.isEqualTo(template)
    GitTranslationFilesFinder.pathOf(template, plain, "xml").assert.isEqualTo("app/src/main/res/values/strings.xml")
  }

  @Test
  fun `Android files are found, counted and written with the base language in the plain folder`() {
    val template = "res/values-{androidLanguageTag}/strings.xml"
    val files =
      listOf(
        "res/values/strings.xml",
        "res/values-cs/strings.xml",
        "res/values/colors.xml",
        "res/values-night/strings.xml",
      )

    val place = GitTranslationFilesFinder.findPlaces(files, plain, listOf("json", "xml")).single()
    val count = GitTranslationFilesFinder.count(template, files, plain, "xml")

    place.template.assert.isEqualTo(template)
    place.examplePath.assert.isEqualTo("res/values/strings.xml")
    count.found.assert.isEqualTo(2)
    count.new.assert.isEqualTo(2)
    GitTranslationFilesFinder.baseFiles(template, plain, "xml").assert.isEqualTo(
      mapOf(
        "res/values/strings.xml" to "res/values/strings.xml",
        "res/values-cs/strings.xml" to "res/values/strings.xml",
        "res/values-pt-rBR/strings.xml" to "res/values/strings.xml",
        "res/values-zh-rCN/strings.xml" to "res/values/strings.xml",
      ),
    )
    GitTranslationFilesFinder
      .renamedFiles(template, plain, "xml")
      .assert
      .isEqualTo(mapOf("res/values-en/strings.xml" to "res/values/strings.xml"))
    GitTranslationFilesFinder.renamedFiles("i18n/{languageTag}.json", plain, "json").assert.isEmpty()
    GitTranslationFilesFinder.isTranslationFile("res/layout/main.xml").assert.isFalse()
    GitTranslationFilesFinder.isTranslationFile("res/values-cs/texts.xml").assert.isTrue()
  }

  @Test
  fun `Apple keeps a language in an lproj folder, and the pattern stands for both files of the pair`() {
    val template = "ios/App/{languageTag}.lproj/Localizable.{extension}"

    apple("ios/App/en.lproj/Localizable.strings").let {
      it.template.assert.isEqualTo(template)
      it.language.assert.isEqualTo("en")
    }
    apple("ios/App/pt-BR.lproj/Localizable.stringsdict").template.assert.isEqualTo(template)
    apple("ios/App/pt_BR.lproj/Localizable.strings")
      .template.assert
      .isEqualTo("ios/App/{snakeLanguageTag}.lproj/Localizable.{extension}")
    apple("ios/App/Base.lproj/Localizable.strings").problem.assert.isEqualTo(GitPathProblem.NO_LANGUAGE)
    apple("ios/App/en.lproj/Localizable.json").problem.assert.isEqualTo(GitPathProblem.WRONG_EXTENSION)
    apple("ios/App/").template.assert.isEqualTo(template)
    apple("ios/App/cs.lproj/").template.assert.isEqualTo(template)
    GitTranslationFilesFinder
      .pathOf(template, plain, "strings")
      .assert
      .isEqualTo("ios/App/en.lproj/Localizable.strings")
  }

  @Test
  fun `an Apple pattern or folder typed in other ways is read the same`() {
    val template = "App/{languageTag}.lproj/Localizable.{extension}"

    apple("App/{languageTag}.lproj/Localizable.strings").template.assert.isEqualTo(template)
    apple("App/cs.lproj").template.assert.isEqualTo(template)
    apple("App/mydict").template.assert.isEqualTo("App/mydict/{languageTag}.lproj/Localizable.{extension}")
  }

  @Test
  fun `keys without a namespace go to the file the platform expects, where the namespace is the file name`() {
    val android = GitTranslationFilesFinder.read("app/res/", namespaced, "xml").template!!
    val apple = GitTranslationFilesFinder.read("App/", namespaced, "strings").template!!
    val catalog = GitTranslationFilesFinder.read("App/", namespaced, "xcstrings").template!!

    GitTranslationFilesFinder.baseFiles(android, namespaced, "xml").keys.assert.containsExactlyInAnyOrder(
      "app/res/values/strings.xml",
      "app/res/values/common.xml",
      "app/res/values/errors.xml",
      "app/res/values-cs/strings.xml",
      "app/res/values-cs/common.xml",
      "app/res/values-cs/errors.xml",
    )
    GitTranslationFilesFinder.renamedFiles(android, namespaced, "xml").values.assert.containsExactlyInAnyOrder(
      "app/res/values/strings.xml",
      "app/res/values/common.xml",
      "app/res/values/errors.xml",
      "app/res/values-cs/strings.xml",
    )
    GitTranslationFilesFinder
      .baseFiles(apple, namespaced, "strings")
      .keys.assert
      .contains("App/en.lproj/Localizable.strings", "App/cs.lproj/common.strings")
    GitTranslationFilesFinder
      .baseFiles(catalog, namespaced, "xcstrings")
      .keys.assert
      .containsExactlyInAnyOrder("App/Localizable.xcstrings", "App/common.xcstrings", "App/errors.xcstrings")
  }

  @Test
  fun `Apple files are found and counted by their strings file`() {
    val template = "App/{languageTag}.lproj/Localizable.{extension}"
    val files =
      listOf("App/en.lproj/Localizable.strings", "App/cs.lproj/Localizable.strings", "App/Base.lproj/Main.strings")

    val place = GitTranslationFilesFinder.findPlaces(files, plain, listOf("json", "strings")).single()
    val count = GitTranslationFilesFinder.count(template, files, plain, "strings")

    place.template.assert.isEqualTo(template)
    place.examplePath.assert.isEqualTo("App/en.lproj/Localizable.strings")
    count.found.assert.isEqualTo(2)
    count.new.assert.isEqualTo(2)
  }

  @Test
  fun `a String Catalog holds every language, so its path is the pattern`() {
    val path = "App/Localizable.xcstrings"
    val catalog = {
      typed: String,
      project: GitFilesProject,
      ->
      GitTranslationFilesFinder.read(typed, project, "xcstrings")
    }

    catalog(path, plain).let {
      it.template.assert.isEqualTo(path)
      it.problem.assert.isNull()
    }
    catalog("App/", plain).template.assert.isEqualTo(path)
    catalog("App/Localizable.json", plain).problem.assert.isEqualTo(GitPathProblem.WRONG_EXTENSION)
    catalog(path, namespaced).problem.assert.isEqualTo(GitPathProblem.NEEDS_NAMESPACE)
    catalog("App/", namespaced).template.assert.isEqualTo("App/{namespace}.xcstrings")
    GitTranslationFilesFinder.pathOf(path, plain, "xcstrings").assert.isEqualTo(path)
    GitTranslationFilesFinder.baseFiles(path, plain, "xcstrings").assert.isEqualTo(mapOf(path to path))
    GitTranslationFilesFinder
      .findPlaces(listOf(path, "i18n/en.json", "i18n/cs.json"), plain, listOf("json", "xcstrings"))
      .map { it.examplePath }
      .assert
      .containsExactly(path, "i18n/en.json")
    GitTranslationFilesFinder.count(path, listOf(path), plain, "xcstrings").let {
      it.found.assert.isEqualTo(1)
      it.new.assert.isEqualTo(0)
    }
    GitTranslationFilesFinder
      .count(path, emptyList(), plain, "xcstrings")
      .new.assert
      .isEqualTo(1)
  }

  @Test
  fun `the place with more project languages comes first, whatever its extension`() {
    val places = places("functions/locales/en.json", "lib/l10n/app_en.arb", "lib/l10n/app_cs.arb")

    places.map { it.template }.assert.containsExactly(
      "lib/l10n/app_{snakeLanguageTag}.arb",
      "functions/locales/{languageTag}.json",
    )
  }

  @Test
  fun `a Flutter file names a language with a region with an underscore`() {
    read("lib/l10n/app_en.arb", extension = "arb").template.assert.isEqualTo("lib/l10n/app_{snakeLanguageTag}.arb")
    read("lib/l10n/en.arb", extension = "arb").template.assert.isEqualTo("lib/l10n/{snakeLanguageTag}.arb")
    read("lib/l10n/app_pt-BR.arb", extension = "arb").template.assert.isEqualTo("lib/l10n/app_{languageTag}.arb")
    read("lib/l10n/", extension = "arb").template.assert.isEqualTo("lib/l10n/{snakeLanguageTag}.arb")
    read("l10n/en/app_en.arb", extension = "arb")
      .template.assert
      .isEqualTo("l10n/{snakeLanguageTag}/app_{snakeLanguageTag}.arb")
  }

  @Test
  fun `a typed Flutter folder is shown again as the file of the base language`() {
    val template = read("lib/l10n/", extension = "arb").template!!
    GitTranslationFilesFinder.pathOf(template, plain, "arb").assert.isEqualTo("lib/l10n/en.arb")
  }

  @Test
  fun `Flutter files that already use a dash are one place and keep it`() {
    val place = places("lib/l10n/app_en.arb", "lib/l10n/app_pt-BR.arb").single()

    place.template.assert.isEqualTo("lib/l10n/app_{languageTag}.arb")
    read(place.examplePath, extension = "arb").template.assert.isEqualTo(place.template)
  }

  @Test
  fun `Flutter files in folders with a dash are one place and keep both separators`() {
    val place = places("l10n/en/app_en.arb", "l10n/pt-BR/app_pt_BR.arb").single()

    place.template.assert.isEqualTo("l10n/{languageTag}/app_{snakeLanguageTag}.arb")
    read(place.examplePath, extension = "arb").template.assert.isEqualTo(place.template)
  }

  @Test
  fun `the place with more project languages comes first`() {
    val places =
      places(
        "examples-app/i18n/en.json",
        "examples-app/i18n/de.json",
        "src/i18n/en.json",
        "src/i18n/cs.json",
        "src/i18n/fr.json",
      )
    places
      .first()
      .template.assert
      .isEqualTo("src/i18n/{languageTag}.json")
  }

  @Test
  fun `left out folders are not searched`() {
    places(
      "node_modules/x/locales/en.json",
      "node_modules/x/locales/cs.json",
      "Tests/data/en.json",
      "Tests/data/cs.json",
      ".github/en.json",
      ".github/cs.json",
      "docs/i18n/en.json",
      "docs/i18n/cs.json",
    ).assert.isEmpty()
  }

  @Test
  fun `a data file named like a language is not a place by itself`() {
    places("data/id.json", "src/config/is.json").assert.isEmpty()
  }

  @Test
  fun `one project language in a known folder is a place`() {
    places("src/locales/en.json").map { it.template }.assert.containsExactly("src/locales/{languageTag}.json")
    places("src/assets/en.json").assert.isEmpty()
  }

  @Test
  fun `one project language in a language folder is a place`() {
    places("public/en/app.json").map { it.template }.assert.containsExactly("public/{languageTag}/app.json")
  }

  @Test
  fun `a folder per language gives one place per file name without namespaces`() {
    places("locales/en/common.json", "locales/cs/common.json", "locales/en/errors.json", "locales/cs/errors.json")
      .map { it.template }
      .assert
      .containsExactly("locales/{languageTag}/common.json", "locales/{languageTag}/errors.json")
  }

  @Test
  fun `a folder per language is one place with namespaces`() {
    places("locales/en/common.json", "locales/cs/common.json", "locales/en/errors.json", project = namespaced)
      .map { it.template }
      .assert
      .containsExactly("locales/{languageTag}/{namespace}.{extension}")
  }

  @Test
  fun `the example of a place is one of its files`() {
    val files = arrayOf("i18n/en.json", "i18n/cs.json", "i18n/common/en.json", "i18n/common/cs.json")
    val place = places(*files, project = namespaced).single()
    place.template.assert.isEqualTo("i18n/{namespace}/{languageTag}.json")
    place.examplePath.assert.isEqualTo("i18n/common/en.json")
  }

  @Test
  fun `the example of every place reads back to its pattern`() {
    places("i18n/en.json", "i18n/cs.json", "i18n/pt_BR.json", "i18n/zh_CN.json", "i18n/de_AT.json").forEach {
      template(it.examplePath).assert.isEqualTo(it.template)
    }
  }

  @Test
  fun `the example is a file the push writes when the base language has none`() {
    places("i18n/de.json", "i18n/cs.json", "i18n/fr.json")
      .single()
      .examplePath.assert
      .isEqualTo("i18n/cs.json")
  }

  @Test
  fun `a place without the namespace is not offered in a project that needs namespaces`() {
    places("locales/en.json", "locales/cs.json", project = namespaced).assert.isEmpty()
  }

  @Test
  fun `mixed spellings give two places, the one the push writes more of first`() {
    val places = places("i18n/en.json", "i18n/cs.json", "i18n/pt_BR.json", "i18n/zh_CN.json", "i18n/de_AT.json")
    places.map { it.template }.assert.containsExactly("i18n/{snakeLanguageTag}.json", "i18n/{languageTag}.json")
  }

  @Test
  fun `at most five places are offered`() {
    val files = (1..7).flatMap { listOf("app$it/i18n/en.json", "app$it/i18n/cs.json") }
    places(*files.toTypedArray()).assert.hasSize(5)
  }

  @Test
  fun `counts the files the push writes`() {
    val count = count("i18n/{languageTag}.json", "i18n/en.json", "i18n/cs.json", "i18n/de.json")
    count.found.assert.isEqualTo(2)
    count.new.assert.isEqualTo(2)
    count.examplePath.assert.isEqualTo("i18n/en.json")
    count.languages.assert.containsExactly("en", "cs")
    count.otherNameExample.assert.isNull()
  }

  @Test
  fun `counts a file per language and namespace`() {
    val files = arrayOf("i18n/en/common.json", "i18n/en.json")
    val count = count("i18n/{languageTag}/{namespace}.{extension}", *files, project = namespaced)
    count.found.assert.isEqualTo(2)
    count.new.assert.isEqualTo(4)
  }

  @Test
  fun `nothing found gives the base language file as the example`() {
    val count = count("i18n/{languageTag}.json")
    count.found.assert.isEqualTo(0)
    count.new.assert.isEqualTo(4)
    count.examplePath.assert.isEqualTo("i18n/en.json")
    count.otherNameExample.assert.isNull()
  }

  @Test
  fun `files the push does not write are other names`() {
    val count = count("i18n/{languageTag}.json", "i18n/en-US.json", "i18n/zh-cn.json")
    count.found.assert.isEqualTo(0)
    count.otherNameExample.assert.isEqualTo("en-US.json")
  }

  @Test
  fun `suggests a folder that only looks like a language`() {
    suggest("src/", "src/ts/app.ts", "src/en/common.json")
      .map { it.path }
      .assert
      .containsExactly("src/en/common.json", "src/ts/")
  }

  @Test
  fun `suggests the folders under the typed folder`() {
    suggest("src/", "src/i18n/en.json", "src/app/main.ts", "lib/x.ts")
      .map { it.path }
      .assert
      .containsExactly("src/app/", "src/i18n/")
  }

  @Test
  fun `suggests folders anywhere while no slash is typed`() {
    suggest("loc", "packages/web/locales/en.json", "locales/en.json", "src/a.ts")
      .map { it.path }
      .assert
      .containsExactly("locales/", "packages/web/locales/")
  }

  @Test
  fun `suggests one file per place with its languages`() {
    val suggestions = suggest("i18n/", "i18n/en.json", "i18n/cs.json", "i18n/de.json", "i18n/readme.json")
    suggestions.map { it.path }.assert.containsExactly("i18n/en.json")
    suggestions
      .single()
      .languageCount.assert
      .isEqualTo(3)
    suggestions
      .single()
      .folder.assert
      .isFalse()
  }

  @Test
  fun `suggests the files of language folders and no language folder`() {
    suggest("locales/", "locales/en/common.json", "locales/cs/common.json")
      .map { it.path }
      .assert
      .containsExactly("locales/en/common.json")
  }

  @Test
  fun `suggests nothing for a pattern`() {
    suggest("i18n/{languageTag}", "i18n/en.json").assert.isEmpty()
  }

  private fun android(path: String) = GitTranslationFilesFinder.read(path, plain, "xml")

  private fun apple(path: String) = GitTranslationFilesFinder.read(path, plain, "strings")

  private fun read(
    path: String,
    project: GitFilesProject = plain,
    extension: String = "json",
  ) = GitTranslationFilesFinder.read(path, project, extension)

  private fun template(
    path: String,
    project: GitFilesProject = plain,
  ) = read(path, project).template

  private fun places(
    vararg files: String,
    project: GitFilesProject = plain,
  ) = GitTranslationFilesFinder.findPlaces(files.toList(), project, listOf("json", "arb"))

  private fun count(
    template: String,
    vararg files: String,
    project: GitFilesProject = plain,
  ) = GitTranslationFilesFinder.count(template, files.toList(), project, "json")

  private fun suggest(
    typed: String,
    vararg files: String,
  ): List<GitPathSuggestion> {
    val folders =
      files
        .flatMap { path -> path.split('/').dropLast(1).runningReduce { folder, name -> "$folder/$name" } }
        .distinct()
    return GitTranslationFilesFinder.suggest(typed, files.filter { it.endsWith(".json") }, folders, plain, "json")
  }
}
