package io.tolgee.ee.component.gitIntegration

import io.tolgee.formats.ExportFormat
import io.tolgee.testing.assert
import org.junit.jupiter.api.Test

class GitFormatGuesserTest {
  @Test
  fun `a file with plain values is flat`() {
    guess("""{"a.b":"x","c":"y"}""").assert.isEqualTo(GitFormatGuess(ExportFormat.JSON, null))
  }

  @Test
  fun `a file with an object value is structured`() {
    guess("""{"a":{"b":"x"},"c":"y"}""").assert.isEqualTo(GitFormatGuess(ExportFormat.JSON, '.'))
  }

  @Test
  fun `a dependency on i18next makes it i18next`() {
    guess("""{"a":"x"}""", """{"dependencies":{"react-i18next":"^15"}}""")
      .assert
      .isEqualTo(GitFormatGuess(ExportFormat.JSON_I18NEXT, null))
    guess("""{"a":{"b":"x"}}""", """{"devDependencies":{"i18next":"^25"}}""")
      .assert
      .isEqualTo(GitFormatGuess(ExportFormat.JSON_I18NEXT, '.'))
  }

  @Test
  fun `another dependency does not make it i18next`() {
    guess("""{"a":"x"}""", """{"name":"i18next-fan","dependencies":{"react-intl":"^7"}}""")
      .assert
      .isEqualTo(GitFormatGuess(ExportFormat.JSON, null))
  }

  @Test
  fun `a pair of plural keys makes it i18next`() {
    guess("""{"cart":{"item_one":"{{count}} item","item_other":"{{count}} items"}}""")
      .assert
      .isEqualTo(GitFormatGuess(ExportFormat.JSON_I18NEXT, '.'))
  }

  @Test
  fun `a key that only ends like a plural does not make it i18next`() {
    guess("""{"step_one":"First"}""").assert.isEqualTo(GitFormatGuess(ExportFormat.JSON, null))
  }

  @Test
  fun `a file that is not an object gives the default`() {
    guess("""["a"]""").assert.isEqualTo(GitFormatGuesser.DEFAULT)
    guess("not json").assert.isEqualTo(GitFormatGuesser.DEFAULT)
    guess(null).assert.isEqualTo(GitFormatGuesser.DEFAULT)
  }

  @Test
  fun `a broken package file is ignored`() {
    guess("""{"a":"x"}""", "{").assert.isEqualTo(GitFormatGuess(ExportFormat.JSON, null))
  }

  private fun guess(
    content: String?,
    packageJson: String? = null,
  ) = GitFormatGuesser.guess(content, packageJson)
}
