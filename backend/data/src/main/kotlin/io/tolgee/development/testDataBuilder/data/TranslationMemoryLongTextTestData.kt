package io.tolgee.development.testDataBuilder.data

class TranslationMemoryLongTextTestData : BaseTestData() {
  val longText = (1..200).joinToString(" ") { "segment$it" }
  val phrase = "This paragraph is part of a very long help text."

  init {
    projectBuilder.apply {
      addLanguage {
        name = "German"
        tag = "de"
      }

      addKey("long-source") {
        addTranslation("en", longText)
        addTranslation("de", "Langer Text")
      }
      addKey("short-source") {
        addTranslation("en", phrase)
        addTranslation("de", "Kurzer Text")
      }
    }
  }
}
