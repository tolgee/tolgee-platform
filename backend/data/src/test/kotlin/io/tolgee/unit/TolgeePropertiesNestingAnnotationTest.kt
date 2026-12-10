package io.tolgee.unit

import io.tolgee.configuration.tolgee.TolgeeProperties
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.springframework.boot.context.properties.NestedConfigurationProperty
import java.lang.reflect.Field
import java.lang.reflect.Modifier
import java.lang.reflect.ParameterizedType

class TolgeePropertiesNestingAnnotationTest {
  @Test
  fun `every field holding properties classes is annotated, so validateNestedProperties reaches it`() {
    assertThat(findUnannotatedNestedFields(TolgeeProperties::class.java)).isEmpty()
  }

  private fun findUnannotatedNestedFields(type: Class<*>): List<String> =
    type.declaredFields
      .filter { !Modifier.isStatic(it.modifiers) }
      .flatMap { field ->
        val nestedTypes = propertiesTypesHeldBy(field)
        if (nestedTypes.isEmpty()) return@flatMap emptyList()
        val own =
          listOfNotNull(
            "${type.simpleName}.${field.name}".takeUnless {
              field.isAnnotationPresent(NestedConfigurationProperty::class.java)
            },
          )
        own + nestedTypes.flatMap { findUnannotatedNestedFields(it) }
      }

  private fun propertiesTypesHeldBy(field: Field): List<Class<*>> {
    val genericArguments =
      (field.genericType as? ParameterizedType)?.actualTypeArguments?.filterIsInstance<Class<*>>().orEmpty()
    return (listOf(field.type) + genericArguments).filter { isPropertiesClass(it) }
  }

  private fun isPropertiesClass(type: Class<*>) = type.name.startsWith("io.tolgee.configuration.") && !type.isEnum
}
