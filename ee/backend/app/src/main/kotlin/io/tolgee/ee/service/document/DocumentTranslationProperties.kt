package io.tolgee.ee.service.document

import io.tolgee.configuration.annotations.DocProperty
import org.springframework.boot.context.properties.ConfigurationProperties
import org.springframework.stereotype.Component

@Component
@ConfigurationProperties(prefix = "tolgee.document-translation")
class DocumentTranslationProperties(
  @DocProperty(hidden = true)
  var gotenbergUrl: String? = null,
)
