package io.tolgee.ee.service.qa.checks

import io.tolgee.ee.service.qa.QaCheckParams
import io.tolgee.ee.service.qa.assertAllHaveType
import io.tolgee.ee.service.qa.assertNoIssues
import io.tolgee.ee.service.qa.assertSingleIssue
import io.tolgee.model.enums.qa.QaCheckType
import io.tolgee.model.enums.qa.QaIssueMessage
import org.junit.jupiter.api.Test

class PunctuationMismatchCheckTest {
  private val check = PunctuationMismatchCheck()

  private fun params(
    text: String,
    base: String? = null,
    baseLanguageTag: String? = null,
    languageTag: String = "en",
  ) = QaCheckParams(
    baseText = base,
    text = text,
    baseLanguageTag = baseLanguageTag,
    languageTag = languageTag,
  )

  @Test
  fun `returns empty when base is null`() {
    check.check(params("Hello.")).assertNoIssues()
  }

  @Test
  fun `returns empty when base is blank`() {
    check.check(params("Hello.", "  ")).assertNoIssues()
  }

  @Test
  fun `returns empty when text is blank`() {
    check.check(params("  ", "Hello.")).assertNoIssues()
  }

  @Test
  fun `returns empty when punctuation matches`() {
    check.check(params("Bonjour.", "Hello.")).assertNoIssues()
  }

  @Test
  fun `returns empty when neither has punctuation`() {
    check.check(params("Bonjour", "Hello")).assertNoIssues()
  }

  @Test
  fun `detects missing punctuation - add`() {
    check.check(params("Bonjour", "Hello.")).assertSingleIssue {
      message(QaIssueMessage.QA_PUNCTUATION_ADD)
      param("punctuation", ".")
      replacement(".")
    }
  }

  @Test
  fun `detects extra punctuation - remove`() {
    check.check(params("Bonjour!", "Hello")).assertSingleIssue {
      message(QaIssueMessage.QA_PUNCTUATION_REMOVE)
      param("punctuation", "!")
      replacement("")
    }
  }

  @Test
  fun `detects different punctuation - replace`() {
    check.check(params("Bonjour!", "Hello.")).assertSingleIssue {
      message(QaIssueMessage.QA_PUNCTUATION_REPLACE)
      param("punctuation", "!")
      param("expected", ".")
      replacement(".")
    }
  }

  @Test
  fun `ignores trailing whitespace`() {
    check.check(params("Bonjour.  ", "Hello.  ")).assertNoIssues()
  }

  @Test
  fun `handles all punctuation types`() {
    for (punct in listOf('.', ',', '!', '?', ':', ';')) {
      check.check(params("Bonjour", "Hello$punct")).assertSingleIssue {
        param("punctuation", punct.toString())
      }
    }
  }

  @Test
  fun `all types are PUNCTUATION_MISMATCH`() {
    check.check(params("Bonjour!", "Hello.")).assertAllHaveType(QaCheckType.PUNCTUATION_MISMATCH)
  }

  @Test
  fun `treats full-width CJK punctuation as equivalent`() {
    check.check(params("どの組織にも所属していません。", "You are not a member of any organization.")).assertNoIssues()
    check.check(params("出了点问题。请稍后再试。", "Something went wrong. Please try again later.")).assertNoIssues()
    check.check(params("よろしいですか？", "Are you sure?")).assertNoIssues()
    check.check(params("完了！", "Done!")).assertNoIssues()
    check.check(params("次の項目：", "The following items:")).assertNoIssues()
    check.check(params("まず、", "First,")).assertNoIssues()
    check.check(params("まず，", "First,")).assertNoIssues()
    check.check(params("一つ目；", "First;")).assertNoIssues()
  }

  @Test
  fun `treats Arabic punctuation as equivalent`() {
    check.check(params("هل أنت متأكد؟", "Are you sure?")).assertNoIssues()
    check.check(params("أولاً،", "First,")).assertNoIssues()
    check.check(params("أولاً؛", "First;")).assertNoIssues()
  }

  @Test
  fun `treats half-width and full-width full stops as equivalent`() {
    check.check(params("完了．", "Done.")).assertNoIssues()
    check.check(params("完了｡", "Done.")).assertNoIssues()
  }

  @Test
  fun `treats full stops of other scripts as equivalent`() {
    check.check(params("ہو گیا۔", "Done.", languageTag = "ur")).assertNoIssues()
    check.check(params("हो गया।", "Done.", languageTag = "hi")).assertNoIssues()
    check.check(params("Պատրաստ է։", "Done.", languageTag = "hy")).assertNoIssues()
    check.check(params("ተከናውኗል።", "Done.", languageTag = "am")).assertNoIssues()
  }

  @Test
  fun `treats the Greek question mark as a question mark`() {
    check.check(params("Είστε σίγουροι;", "Are you sure?", languageTag = "el")).assertNoIssues()
    check.check(params("Είστε σίγουροι\u037E", "Are you sure?", languageTag = "el")).assertNoIssues()
  }

  @Test
  fun `does not treat a semicolon as a question mark outside Greek`() {
    check.check(params("Jste si jistí;", "Are you sure?", languageTag = "cs")).assertSingleIssue {
      message(QaIssueMessage.QA_PUNCTUATION_REPLACE)
      replacement("?")
    }
  }

  @Test
  fun `treats a Greek base question mark as a question mark`() {
    check.check(params("Are you sure?", "Είστε σίγουροι;", baseLanguageTag = "el")).assertNoIssues()
  }

  @Test
  fun `suggests punctuation of the translation language when replacing`() {
    check.check(params("よろしいですか。", "Are you sure?", languageTag = "ja")).assertSingleIssue {
      message(QaIssueMessage.QA_PUNCTUATION_REPLACE)
      replacement("？")
      position(7, 8)
      param("punctuation", "。")
      param("expected", "？")
    }
  }

  @Test
  fun `suggests punctuation of the translation language when adding`() {
    listOf(
      Triple("ja", "こんにちは", "。"),
      Triple("zh-Hans", "你好", "。"),
      Triple("ur", "ہو گیا", "۔"),
      Triple("cs", "Ahoj", "."),
    ).forEach { (tag, text, expected) ->
      check.check(params(text, "Hello.", languageTag = tag)).assertSingleIssue {
        message(QaIssueMessage.QA_PUNCTUATION_ADD)
        replacement(expected)
        param("punctuation", expected)
      }
    }
    listOf(
      Triple("ar", "هل أنت متأكد", "؟"),
      Triple("fa", "مطمئنی", "؟"),
      Triple("el", "Είστε σίγουροι", ";"),
      Triple("ko", "확실합니까", "?"),
    ).forEach { (tag, text, expected) ->
      check.check(params(text, "Are you sure?", languageTag = tag)).assertSingleIssue {
        message(QaIssueMessage.QA_PUNCTUATION_ADD)
        replacement(expected)
      }
    }
    check.check(params("まず", "First,", languageTag = "ja")).assertSingleIssue { replacement("、") }
    check.check(params("首先", "First,", languageTag = "zh")).assertSingleIssue { replacement("，") }
  }

  @Test
  fun `suggests the full stop of more scripts when adding`() {
    listOf(
      Triple("hi", "हो गया", "\u0964"),
      Triple("bn", "হয়ে গেছে", "\u0964"),
      Triple("ne", "भयो", "\u0964"),
      Triple("hy", "Պատրաստ է", "\u0589"),
      Triple("am", "ተከናውኗል", "\u1362"),
      Triple("km", "រួចរាល់", "\u17D4"),
      Triple("my", "ပြီးပါပြီ", "\u104B"),
    ).forEach { (tag, text, expected) ->
      check.check(params(text, "Done.", languageTag = tag)).assertSingleIssue {
        message(QaIssueMessage.QA_PUNCTUATION_ADD)
        replacement(expected)
      }
    }
    check.check(params("መጀመሪያ", "First,", languageTag = "am")).assertSingleIssue { replacement("\u1363") }
    check.check(params("መጀመሪያ", "First;", languageTag = "am")).assertSingleIssue { replacement("\u1364") }
    check.check(params("ပထမ", "First,", languageTag = "my")).assertSingleIssue { replacement("\u104A") }
  }

  @Test
  fun `suggests the question mark of Cantonese, Sorani and Pashto when adding`() {
    check.check(params("确定吗", "Sure?", languageTag = "yue")).assertSingleIssue { replacement("？") }
    check.check(params("دڵنیایت", "Sure?", languageTag = "ckb")).assertSingleIssue { replacement("؟") }
    check.check(params("ډاډه یې", "Sure?", languageTag = "ps")).assertSingleIssue { replacement("؟") }
  }

  @Test
  fun `treats Ethiopic, Khmer and Burmese marks as equivalent`() {
    check.check(params("መጀመሪያ\u1363", "First,", languageTag = "am")).assertNoIssues()
    check.check(params("መጀመሪያ\u1364", "First;", languageTag = "am")).assertNoIssues()
    check.check(params("រួចរាល់\u17D4", "Done.", languageTag = "km")).assertNoIssues()
    check.check(params("ပြီးပါပြီ\u104B", "Done.", languageTag = "my")).assertNoIssues()
    check.check(params("ပထမ\u104A", "First,", languageTag = "my")).assertNoIssues()
  }

  @Test
  fun `treats the Greek ano teleia as a semicolon only in Greek`() {
    check.check(params("Πρώτα\u0387", "First;", languageTag = "el")).assertNoIssues()
    check.check(params("Πρώτα\u00B7", "First;", languageTag = "el")).assertNoIssues()
    check.check(params("Πρώτα", "First;", languageTag = "el")).assertSingleIssue {
      message(QaIssueMessage.QA_PUNCTUATION_ADD)
      replacement("\u0387")
    }
    check.check(params("Primer\u00B7", "First;", languageTag = "ca")).assertSingleIssue {
      message(QaIssueMessage.QA_PUNCTUATION_ADD)
      replacement(";")
    }
  }

  @Test
  fun `accepts a Thai translation without a full stop`() {
    check.check(params("เสร็จแล้ว", "Done.", languageTag = "th")).assertNoIssues()
  }

  @Test
  fun `requires other marks in Thai`() {
    check.check(params("เสร็จแล้วหรือ", "Done?", languageTag = "th")).assertSingleIssue {
      message(QaIssueMessage.QA_PUNCTUATION_ADD)
    }
    check.check(params("เสร็จแล้ว!", "Done.", languageTag = "th")).assertSingleIssue {
      message(QaIssueMessage.QA_PUNCTUATION_REPLACE)
    }
  }

  @Test
  fun `suggests ASCII punctuation when the base uses localized punctuation`() {
    check.check(params("Hello", "こんにちは。", baseLanguageTag = "ja")).assertSingleIssue {
      message(QaIssueMessage.QA_PUNCTUATION_ADD)
      replacement(".")
    }
  }

  @Test
  fun `still flags localized punctuation missing in base`() {
    check.check(params("こんにちは。", "Hello", languageTag = "ja")).assertSingleIssue {
      message(QaIssueMessage.QA_PUNCTUATION_REMOVE)
      position(5, 6)
      param("punctuation", "。")
    }
  }

  @Test
  fun `accepts a Greek semicolon for a base semicolon`() {
    check.check(params("Επιλέξτε ένα;", "Choose one;", languageTag = "el")).assertNoIssues()
  }

  @Test
  fun `understands language tags written with an underscore`() {
    check.check(params("Είστε σίγουροι;", "Are you sure?", languageTag = "el_GR")).assertNoIssues()
    check.check(params("你好", "Hello.", languageTag = "zh_CN")).assertSingleIssue {
      message(QaIssueMessage.QA_PUNCTUATION_ADD)
      replacement("。")
    }
  }

  @Test
  fun `suggests a question mark for a semicolon that translates a Greek question`() {
    check.check(params("Are you sure;", "Είστε σίγουροι;", baseLanguageTag = "el")).assertSingleIssue {
      message(QaIssueMessage.QA_PUNCTUATION_REPLACE)
      replacement("?")
      param("punctuation", ";")
      param("expected", "?")
    }
  }

  @Test
  fun `ignores an invisible direction mark after the punctuation`() {
    check.check(params("هل أنت متأكد؟\u200F", "Are you sure?", languageTag = "ar")).assertNoIssues()
    check.check(params("בטוח?\u200F ", "Are you sure?", languageTag = "he")).assertNoIssues()
  }

  @Test
  fun `adds missing punctuation before a trailing direction mark`() {
    check.check(params("مرحبا\u200F", "Hello.", languageTag = "ar")).assertSingleIssue {
      message(QaIssueMessage.QA_PUNCTUATION_ADD)
      position(5, 5)
    }
  }

  @Test
  fun `ignores an invisible direction mark after the base punctuation`() {
    check.check(params("Are you sure?", "هل أنت متأكد؟\u200F", baseLanguageTag = "ar")).assertNoIssues()
    check.check(params("Are you sure", "هل أنت متأكد؟\u200F", baseLanguageTag = "ar")).assertSingleIssue {
      message(QaIssueMessage.QA_PUNCTUATION_ADD)
      replacement("?")
    }
  }

  @Test
  fun `ignores other invisible format characters after the punctuation`() {
    listOf("\u061C", "\u202C", "\u2069", "\u200B", "\uFEFF").forEach { mark ->
      check.check(params("نص.$mark", "Text.", languageTag = "ar")).assertNoIssues()
    }
  }

  @Test
  fun `treats the ellipsis character as terminal punctuation`() {
    check.check(params("Bonjour…", "Hello…")).assertNoIssues()
    check.check(params("Bonjour", "Hello…")).assertSingleIssue {
      message(QaIssueMessage.QA_PUNCTUATION_ADD)
      param("punctuation", "…")
      replacement("…")
    }
  }

  @Test
  fun `asks for the ellipsis character when the translation uses three dots`() {
    check.check(params("Bonjour...", "Hello…")).assertSingleIssue {
      message(QaIssueMessage.QA_PUNCTUATION_REPLACE)
      param("punctuation", "...")
      param("expected", "…")
      replacement("…")
      position(7, 10)
    }
  }

  @Test
  fun `asks for three dots when the translation uses the ellipsis character`() {
    check.check(params("Bonjour…", "Hello...")).assertSingleIssue {
      message(QaIssueMessage.QA_PUNCTUATION_REPLACE)
      param("punctuation", "…")
      param("expected", "...")
      replacement("...")
      position(7, 8)
    }
  }

  @Test
  fun `leaves matching three dots alone`() {
    check.check(params("Bonjour...", "Hello...")).assertNoIssues()
  }

  @Test
  fun `flags a period when the source uses an ellipsis`() {
    check.check(params("Bonjour.", "Hello…")).assertSingleIssue {
      message(QaIssueMessage.QA_PUNCTUATION_REPLACE)
      param("punctuation", ".")
      param("expected", "…")
      replacement("…")
    }
  }

  @Test
  fun `accepts three dots and a single ellipsis character in Chinese and Japanese`() {
    listOf("zh-Hans" to "你好", "zh-Hant" to "你好", "ja" to "こんにちは").forEach { (tag, text) ->
      check.check(params("$text...", "Hello…", languageTag = tag)).assertNoIssues()
      check.check(params("$text…", "Hello…", languageTag = tag)).assertNoIssues()
    }
    check.check(params("こんにちは…", "Hello...", languageTag = "ja")).assertNoIssues()
  }

  @Test
  fun `suggests the double ellipsis in Chinese and Japanese`() {
    check.check(params("你好", "Hello…", languageTag = "zh-Hans")).assertSingleIssue {
      message(QaIssueMessage.QA_PUNCTUATION_ADD)
      replacement("……")
    }
    check.check(params("你好。", "Hello...", languageTag = "zh-Hans")).assertSingleIssue {
      message(QaIssueMessage.QA_PUNCTUATION_REPLACE)
      replacement("……")
    }
    check.check(params("こんにちは。。。", "Hello…", languageTag = "ja")).assertSingleIssue {
      message(QaIssueMessage.QA_PUNCTUATION_REPLACE)
      param("punctuation", "。。。")
      replacement("……")
      position(5, 8)
    }
  }

  @Test
  fun `accepts the double ellipsis in Chinese and Japanese`() {
    check.check(params("你好……", "Hello…", languageTag = "zh-Hans")).assertNoIssues()
    check.check(params("こんにちは……", "Hello…", languageTag = "ja")).assertNoIssues()
  }

  @Test
  fun `accepts any ellipsis form in Chinese when the source uses three dots`() {
    check.check(params("你好...", "Hello...", languageTag = "zh-Hans")).assertNoIssues()
    check.check(params("你好……", "Hello...", languageTag = "zh-Hans")).assertNoIssues()
  }

  @Test
  fun `localizes a double ellipsis source for other languages`() {
    val input = params("Hello...", "こんにちは……", languageTag = "en", baseLanguageTag = "ja")
    check.check(input).assertSingleIssue {
      message(QaIssueMessage.QA_PUNCTUATION_REPLACE)
      param("punctuation", "...")
      param("expected", "…")
      replacement("…")
    }
  }

  @Test
  fun `removes three dots when the source has no punctuation`() {
    check.check(params("Bonjour...", "Hello")).assertSingleIssue {
      message(QaIssueMessage.QA_PUNCTUATION_REMOVE)
      param("punctuation", "...")
      replacement("")
      position(7, 10)
    }
  }

  @Test
  fun `treats a mixed run of dots and the ellipsis character as one ellipsis`() {
    check.check(params("Bonjour...…", "Hello")).assertSingleIssue {
      message(QaIssueMessage.QA_PUNCTUATION_REMOVE)
      param("punctuation", "...…")
      replacement("")
      position(7, 11)
    }
    check.check(params("Bonjour...…", "Hello…")).assertNoIssues()
  }

  @Test
  fun `asks for the ellipsis character when the source mixes dots and the ellipsis character`() {
    check.check(params("Bonjour...", "Hello...…")).assertSingleIssue {
      message(QaIssueMessage.QA_PUNCTUATION_REPLACE)
      param("punctuation", "...")
      param("expected", "…")
      replacement("…")
      position(7, 10)
    }
  }

  @Test
  fun `replaces two trailing dots as a whole`() {
    check.check(params("Bonjour..", "Hello…")).assertSingleIssue {
      message(QaIssueMessage.QA_PUNCTUATION_REPLACE)
      param("punctuation", "..")
      param("expected", "…")
      replacement("…")
      position(7, 9)
    }
    check.check(params("Bonjour..", "Hello!")).assertSingleIssue {
      message(QaIssueMessage.QA_PUNCTUATION_REPLACE)
      param("punctuation", "..")
      replacement("!")
      position(7, 9)
    }
    check.check(params("Bonjour..", "Hello.")).assertNoIssues()
  }

  @Test
  fun `compares the whole run of trailing marks`() {
    check.check(params("Wirklich?", "Really?!", languageTag = "de")).assertSingleIssue {
      message(QaIssueMessage.QA_PUNCTUATION_REPLACE)
      param("punctuation", "?")
      param("expected", "?!")
      replacement("?!")
      position(8, 9)
    }
    check.check(params("Bonjour!", "Hello?!")).assertSingleIssue {
      message(QaIssueMessage.QA_PUNCTUATION_REPLACE)
      replacement("?!")
      position(7, 8)
    }
    check.check(params("Bonjour!!", "Hello.")).assertSingleIssue {
      message(QaIssueMessage.QA_PUNCTUATION_REPLACE)
      param("punctuation", "!!")
      replacement(".")
      position(7, 9)
    }
    check.check(params("Bonjour…!", "Hello…")).assertSingleIssue {
      message(QaIssueMessage.QA_PUNCTUATION_REPLACE)
      param("punctuation", "…!")
      replacement("…")
      position(7, 9)
    }
  }

  @Test
  fun `requires the marks in the same order`() {
    check.check(params("Bonjour!?", "Hello?!")).assertSingleIssue {
      message(QaIssueMessage.QA_PUNCTUATION_REPLACE)
      param("punctuation", "!?")
      replacement("?!")
      position(7, 9)
    }
  }

  @Test
  fun `does not skip closing brackets`() {
    check.check(params("Danke 😊", "Thanks :)", languageTag = "de")).assertNoIssues()
  }

  @Test
  fun `accepts its own suggestion`() {
    val languages =
      listOf("en", "zh", "yue", "ja", "ar", "fa", "ckb", "ps", "ur", "hi", "bn", "ne", "hy", "am", "km", "my", "el")
    val sources = listOf("Hello.", "Hello…", "Hello...", "Hello?!", "Hello,", "Hello:", "Hello;", "Hello!!")
    languages.forEach { tag ->
      sources.forEach { base ->
        val suggestion = check.check(params("Text", base, languageTag = tag)).single().replacement
        check.check(params("Text$suggestion", base, languageTag = tag)).assertNoIssues()
      }
    }
  }

  @Test
  fun `accepts three dots for a source that repeats a non-ASCII full stop`() {
    val suggestion = check.check(params("Hello", "こんにちは。。。", baseLanguageTag = "ja")).single().replacement
    check.check(params("Hello$suggestion", "こんにちは。。。", baseLanguageTag = "ja")).assertNoIssues()
  }

  @Test
  fun `requires repeated marks to match`() {
    check.check(params("Wow!", "Wow!!", languageTag = "de")).assertSingleIssue {
      message(QaIssueMessage.QA_PUNCTUATION_REPLACE)
      param("punctuation", "!")
      replacement("!!")
    }
  }

  @Test
  fun `looks at the marks before closing quotes`() {
    check.check(params("Er sagte „Hallo“.", "He said \"Hi.\"", languageTag = "de")).assertNoIssues()
    check.check(params("Klikněte na „Uložit.“", "Click \"Save\".", languageTag = "cs")).assertNoIssues()
    check.check(params("Il a dit « Bonjour. »", "He said \"Hi.\"", languageTag = "fr")).assertNoIssues()
    check.check(params("Klikněte na „Uložit!“", "Click \"Save\".", languageTag = "cs")).assertSingleIssue {
      message(QaIssueMessage.QA_PUNCTUATION_REPLACE)
      replacement(".")
      position(19, 20)
    }
    check.check(params("Klikněte na „Uložit“", "Click \"Save\".", languageTag = "cs")).assertSingleIssue {
      message(QaIssueMessage.QA_PUNCTUATION_ADD)
      position(20, 20)
    }
  }
}
