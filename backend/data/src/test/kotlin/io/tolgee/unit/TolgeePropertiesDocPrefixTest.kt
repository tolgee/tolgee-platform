package io.tolgee.unit

import io.tolgee.configuration.annotations.DocProperty
import io.tolgee.configuration.tolgee.TolgeeProperties
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.springframework.boot.context.properties.bind.DataObjectPropertyName
import java.lang.reflect.Modifier

class TolgeePropertiesDocPrefixTest {
  @Test
  fun `every documented prefix is the key the properties class is bound at`() {
    assertThat(findDocPrefixMismatches(TolgeeProperties::class.java, "tolgee")).isEmpty()
  }

  private fun findDocPrefixMismatches(
    type: Class<*>,
    boundAt: String,
  ): List<String> {
    val documented = type.getAnnotation(DocProperty::class.java)?.prefix.orEmpty()
    val own =
      listOfNotNull(
        "${type.simpleName} is documented at $documented but bound at $boundAt"
          .takeIf { documented.isNotEmpty() && documented != boundAt },
      )
    return own +
      type.declaredFields
        .filter { !Modifier.isStatic(it.modifiers) && !it.type.isEnum }
        .filter { it.type.name.startsWith("io.tolgee.configuration.") }
        .flatMap { findDocPrefixMismatches(it.type, "$boundAt.${DataObjectPropertyName.toDashedForm(it.name)}") }
  }
}
