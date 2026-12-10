package io.tolgee.unit

import io.tolgee.configuration.tolgee.SelfValidatingProperties
import io.tolgee.configuration.tolgee.validateNestedProperties
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.springframework.boot.context.properties.NestedConfigurationProperty

class ValidateNestedPropertiesTest {
  class Validator : SelfValidatingProperties {
    var validated = false

    override fun validate() {
      validated = true
    }
  }

  class Root {
    @NestedConfigurationProperty
    var inList: List<Validator> = listOf(Validator())

    @NestedConfigurationProperty
    var inMap: Map<String, Validator> = mapOf("key" to Validator())
  }

  @Test
  fun `validates properties held in lists and maps`() {
    val root = Root()

    validateNestedProperties(root)

    assertThat(root.inList.single().validated).isTrue()
    assertThat(root.inMap.getValue("key").validated).isTrue()
  }
}
