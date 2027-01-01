package io.tolgee.component.machineTranslation.providers

import com.google.cloud.translate.Translate
import io.tolgee.component.machineTranslation.MtValueProvider
import io.tolgee.configuration.tolgee.TolgeeProperties
import org.springframework.beans.factory.config.ConfigurableBeanFactory
import org.springframework.context.annotation.Scope
import org.springframework.stereotype.Component

@Component
@Scope(value = ConfigurableBeanFactory.SCOPE_SINGLETON)
class GoogleTranslationProvider(
  private val tolgeeProperties: TolgeeProperties,
  private val translate: Translate?,
) : AbstractMtValueProvider() {
  private val googleMachineTranslationProperties get() = tolgeeProperties.machineTranslation.google
  override val isEnabled: Boolean
    get() = !googleMachineTranslationProperties.apiKey.isNullOrEmpty()

  override fun translateViaProvider(params: ProviderTranslateParams): MtValueProvider.MtResult {
    // format("html") tells Google to parse the text as HTML and preserve tags as-is, so our
    // <x id="tolgee-number"> placeholder survives translation intact.
    val format = if (params.containsNumberTag) "html" else "text"
    val result =
      translateService
        .translate(
          params.text,
          Translate.TranslateOption.sourceLanguage(params.sourceLanguageTag),
          Translate.TranslateOption.targetLanguage(params.targetLanguageTag),
          Translate.TranslateOption.format(format),
        ).translatedText
    return MtValueProvider.MtResult(
      result,
      params.text.length * 100,
    )
  }

  private val translateService by lazy {
    translate ?: throw IllegalStateException("Google Translate is not injected")
  }

  override val supportedLanguages =
    arrayOf(
      "af",
      "sq",
      "am",
      "ar",
      "hy",
      "az",
      "eu",
      "be",
      "bn",
      "bs",
      "bg",
      "ca",
      "ceb",
      "ny",
      "zh-CN",
      "zh-TW",
      "zh-Hans",
      "zh-Hant",
      "co",
      "hr",
      "cs",
      "da",
      "nl",
      "en",
      "eo",
      "et",
      "tl",
      "fi",
      "fr",
      "fy",
      "gl",
      "ka",
      "de",
      "el",
      "gu",
      "ht",
      "ha",
      "haw",
      "iw",
      "hi",
      "hmn",
      "hu",
      "is",
      "ig",
      "id",
      "ga",
      "it",
      "ja",
      "jw",
      "kn",
      "kk",
      "km",
      "rw",
      "ko",
      "ku",
      "ky",
      "lo",
      "la",
      "lv",
      "lt",
      "lb",
      "mk",
      "mg",
      "ms",
      "ml",
      "mt",
      "mi",
      "mr",
      "mn",
      "my",
      "ne",
      "no",
      "or",
      "ps",
      "fa",
      "pl",
      "pt",
      "pa",
      "ro",
      "ru",
      "sm",
      "gd",
      "sr",
      "st",
      "sn",
      "sd",
      "si",
      "sk",
      "sl",
      "so",
      "es",
      "su",
      "sw",
      "sv",
      "tg",
      "ta",
      "tt",
      "te",
      "th",
      "tr",
      "tk",
      "uk",
      "ur",
      "ug",
      "uz",
      "vi",
      "cy",
      "xh",
      "yi",
      "yo",
      "zu",
      "he",
      "zh",
      "as",
      "ay",
      "bm",
      "bho",
      "dv",
      "doi",
      "ee",
      "gn",
      "ha",
      "ilo",
      "rw",
      "gom",
      "kri",
      "ln",
      "lg",
      "lb",
      "mai",
      "mni-Mtei",
      "lus",
      "om",
      "qu",
      "gd",
      "nso",
      "st",
      "tg",
      "ti",
      "ts",
      "ak",
    )
  override val formalitySupportingLanguages: Array<String>? = null
}
