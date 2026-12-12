package io.tolgee.mcp.tools

import com.fasterxml.jackson.annotation.JsonUnwrapped
import io.swagger.v3.oas.annotations.media.Schema
import kotlin.reflect.KClass
import kotlin.reflect.KType
import kotlin.reflect.KTypeParameter
import kotlin.reflect.full.createType
import kotlin.reflect.full.findAnnotation
import kotlin.reflect.full.hasAnnotation
import kotlin.reflect.full.isSubclassOf
import kotlin.reflect.full.memberProperties
import kotlin.reflect.full.primaryConstructor

/**
 * The JSON Schema of a tool's result, read from the data class the tool returns, so the schema and the JSON cannot
 * differ: every constructor property is a required field, a nullable one may be null, and no other field is allowed.
 * Fails on a class it cannot describe exactly, which happens when the server starts.
 */
fun outputSchema(type: KType): Map<String, Any?> {
  val properties = properties(type)
  return mapOf(
    "type" to "object",
    "properties" to properties,
    "additionalProperties" to false,
    "required" to properties.keys.toList(),
  )
}

private fun properties(type: KType): Map<String, Map<String, Any?>> {
  val resultClass = type.classifier as KClass<*>
  val constructor = resultClass.primaryConstructor
  require(resultClass.isData && constructor != null) { "$resultClass has to be a data class to be a tool result" }
  require(resultClass.memberProperties.size == constructor.parameters.size) {
    "$resultClass has a property outside its constructor, which would be returned without being in the schema"
  }
  val typeArguments = resultClass.typeParameters.zip(type.arguments.map { it.type }).toMap()
  return constructor.parameters
    .flatMap { parameter ->
      val parameterType = parameter.type.withArguments(typeArguments)
      if (parameter.hasAnnotation<JsonUnwrapped>()) return@flatMap properties(parameterType).toList()
      val description =
        requireNotNull(parameter.findAnnotation<Schema>()?.description?.ifEmpty { null }) {
          "$resultClass.${parameter.name} has no @Schema description"
        }
      listOf(parameter.name!! to valueSchema(parameterType) + ("description" to description))
    }.toMap()
}

private fun KType.withArguments(typeArguments: Map<KTypeParameter, KType?>): KType {
  val classifier = classifier
  if (classifier is KTypeParameter) return requireNotNull(typeArguments[classifier]) { "$classifier is not known" }
  return (classifier as KClass<*>).createType(
    arguments.map { it.copy(type = it.type?.withArguments(typeArguments)) },
    isMarkedNullable,
  )
}

private fun valueSchema(type: KType): Map<String, Any?> {
  val schema = nonNullSchema(type)
  if (!type.isMarkedNullable) return schema
  val nullable = schema + ("type" to listOf(schema["type"], "null"))
  val allowedValues = schema["enum"] as? List<*> ?: return nullable
  return nullable + ("enum" to allowedValues + null)
}

private fun nonNullSchema(type: KType): Map<String, Any?> {
  val valueClass = type.classifier as KClass<*>
  if (valueClass == String::class) return mapOf("type" to "string")
  if (valueClass == Boolean::class) return mapOf("type" to "boolean")
  if (valueClass.isSubclassOf(Number::class)) return mapOf("type" to "number")
  if (valueClass.java.isEnum) {
    return mapOf("type" to "string", "enum" to valueClass.java.enumConstants.map { (it as Enum<*>).name })
  }
  if (valueClass.isSubclassOf(Collection::class)) {
    return mapOf("type" to "array", "items" to valueSchema(type.arguments.single().type!!))
  }
  if (valueClass.isSubclassOf(Map::class)) return mapOf("type" to "object")
  return outputSchema(type)
}
