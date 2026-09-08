package io.tolgee.component.machineTranslation.providers

import io.tolgee.component.machineTranslation.MtValueProvider
import io.tolgee.configuration.tolgee.TolgeeProperties
import io.tolgee.model.mtServiceConfig.Formality
import org.springframework.beans.factory.config.ConfigurableBeanFactory
import org.springframework.context.annotation.Scope
import org.springframework.stereotype.Component
import software.amazon.awssdk.services.translate.TranslateClient
import software.amazon.awssdk.services.translate.model.TranslateTextRequest
import software.amazon.awssdk.services.translate.model.TranslationSettings
import software.amazon.awssdk.services.translate.model.Formality as AwsFormality

@Component
@Scope(value = ConfigurableBeanFactory.SCOPE_SINGLETON)
class AwsMtValueProvider(
  private val tolgeeProperties: TolgeeProperties,
  private val amazonTranslate: TranslateClient?,
) : AbstractMtValueProvider() {
  private val awsMachineTranslationProperties get() = tolgeeProperties.machineTranslation.aws

  override val placeholderProtector = HtmlNoTranslatePlaceholderProtector

  override val isEnabled: Boolean
    get() =
      awsMachineTranslationProperties.enabled
        ?: (awsMachineTranslationProperties.accessKey != null && awsMachineTranslationProperties.secretKey != null)

  override fun getSuitableTag(tag: String): String? {
    // AWS Translate does not support zh-Hant; use zh-TW for Chinese (Traditional).
    // docs: https://docs.aws.amazon.com/translate/latest/dg/what-is-languages.html
    if (tag.equals("zh-Hant", ignoreCase = true)) {
      return super.getSuitableTag("zh-TW")
    }
    return super.getSuitableTag(tag)
  }

  override fun translateViaProvider(params: ProviderTranslateParams): MtValueProvider.MtResult {
    val result =
      translateService.translateText(
        TranslateTextRequest
          .builder()
          .sourceLanguageCode(params.sourceLanguageTag)
          .targetLanguageCode(params.targetLanguageTag)
          .settings(getSettings(params))
          .text(params.text)
          // text/html is required for AWS to honor the translate="no" no-translate tag, so our
          // <x id="tolgee-number"> placeholder (wrapped by HtmlNoTranslatePlaceholderProtector)
          // survives translation intact.
          // https://docs.aws.amazon.com/translate/latest/dg/customizing-translations-tags.html
          .contentType(if (params.containsNumberTag) "text/html" else "text/plain")
          .build(),
      )

    return MtValueProvider.MtResult(
      result.translatedText(),
      params.text.length * 100,
    )
  }

  private val translateService by lazy {
    amazonTranslate ?: throw IllegalStateException("AmazonTranslate is not injected")
  }

  private fun getAwsFormality(params: ProviderTranslateParams): AwsFormality? {
    if (!isFormalitySupported(params.targetLanguageTag)) {
      return null
    }
    return when (params.formality) {
      Formality.FORMAL -> AwsFormality.FORMAL
      Formality.INFORMAL -> AwsFormality.INFORMAL
      else -> null
    }
  }

  private fun getSettings(params: ProviderTranslateParams): TranslationSettings {
    val formality = getAwsFormality(params) ?: return TranslationSettings.builder().build()
    return TranslationSettings
      .builder()
      .formality(formality)
      .build()
  }

  override val formalitySupportingLanguages =
    arrayOf(
      "nl",
      "fr",
      "fr-CA",
      "de",
      "hi",
      "it",
      "ja",
      "ko",
      "pt-PT",
      "es",
      "es-MX",
    )

  override val supportedLanguages =
    arrayOf(
      "af",
      "sq",
      "am",
      "ar",
      "hy",
      "az",
      "bn",
      "bs",
      "bg",
      "ca",
      "zh",
      "zh-TW",
      "hr",
      "cs",
      "da",
      "fa-AF",
      "nl",
      "en",
      "et",
      "fa",
      "tl",
      "fi",
      "fr",
      "fr-CA",
      "ka",
      "de",
      "el",
      "gu",
      "ht",
      "ha",
      "he",
      "hi",
      "hu",
      "is",
      "id",
      "ga",
      "it",
      "ja",
      "kn",
      "kk",
      "ko",
      "lv",
      "lt",
      "mk",
      "ms",
      "ml",
      "mt",
      "mr",
      "mn",
      "no",
      "ps",
      "pl",
      "pt",
      "pt-PT",
      "pa",
      "ro",
      "ru",
      "sr",
      "si",
      "sk",
      "sl",
      "so",
      "es",
      "es-MX",
      "sw",
      "sv",
      "ta",
      "te",
      "th",
      "tr",
      "uk",
      "ur",
      "uz",
      "vi",
      "cy",
    )
}
