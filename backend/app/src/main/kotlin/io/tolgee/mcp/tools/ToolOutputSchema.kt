package io.tolgee.mcp.tools

import com.fasterxml.jackson.annotation.JsonUnwrapped
import io.swagger.v3.oas.annotations.media.Schema
import kotlin.reflect.KClass
import kotlin.reflect.KFunction
import kotlin.reflect.KProperty1
import kotlin.reflect.KType
import kotlin.reflect.KTypeParameter
import kotlin.reflect.full.createType
import kotlin.reflect.full.findAnnotation
import kotlin.reflect.full.hasAnnotation
import kotlin.reflect.full.isSubclassOf
import kotlin.reflect.full.memberProperties
import kotlin.reflect.full.primaryConstructor
import kotlin.reflect.full.withNullability
import kotlin.reflect.jvm.javaField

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
  val constructor = requireJsonFollowsConstructor(resultClass)
  val typeArguments = resultClass.typeParameters.zip(type.arguments.map { it.type }).toMap()
  val properties =
    constructor.parameters.flatMap { parameter ->
      val name = "$resultClass.${parameter.name}"
      require(parameter.annotations.all { it is Schema || it.isPlainUnwrapped() }) {
        "$name has an annotation that may change its JSON without changing its schema"
      }
      val parameterType = parameter.type.withArguments(typeArguments)
      if (parameter.hasAnnotation<JsonUnwrapped>()) {
        require(!parameterType.isMarkedNullable) { "$name is unwrapped, so it cannot be nullable" }
        return@flatMap properties(parameterType).toList()
      }
      val description =
        requireNotNull(parameter.findAnnotation<Schema>()?.description?.ifEmpty { null }) {
          "$name has no @Schema description"
        }
      listOf(parameter.name!! to valueSchema(parameterType) + ("description" to description))
    }
  val names = properties.map { it.first }
  require(names.size == names.toSet().size) { "$resultClass has two fields of the same name: $names" }
  return properties.toMap()
}

// The SDK checks each result against its schema only after the tool has run, so a result class these checks let
// through with a JSON that differs from its schema turns a successful write into an error the agent may retry.
private fun requireJsonFollowsConstructor(resultClass: KClass<*>): KFunction<*> {
  val constructor = resultClass.primaryConstructor
  require(resultClass.isData && constructor != null) { "$resultClass has to be a data class to be a tool result" }
  require(resultClass.memberProperties.size == constructor.parameters.size) {
    "$resultClass has a property outside its constructor, which would be returned without being in the schema"
  }
  val unwrapped =
    constructor.parameters
      .filter { it.hasAnnotation<JsonUnwrapped>() }
      .map { it.name }
      .toSet()
  requireNoJacksonAnnotations(
    resultClass,
    resultClass.annotations +
      resultClass.memberProperties.flatMap { property ->
        // Kotlin copies a parameter's @JsonUnwrapped to its property; properties() checks it on the parameter
        property.allAnnotations().filterNot { it.isPlainUnwrapped() && property.name in unwrapped }
      },
  )
  return constructor
}

private fun KProperty1<*, *>.allAnnotations() = annotations + getter.annotations + javaField?.annotations.orEmpty()

private fun requireNoJacksonAnnotations(
  owner: KClass<*>,
  annotations: List<Annotation>,
) {
  val jackson =
    annotations.filter {
      it.annotationClass.java.packageName
        .startsWith("com.fasterxml.jackson")
    }
  require(jackson.isEmpty()) { "$owner has $jackson, which may change its JSON without changing its schema" }
}

private fun Annotation.isPlainUnwrapped() = this is JsonUnwrapped && prefix.isEmpty() && suffix.isEmpty()

private fun KType.withArguments(typeArguments: Map<KTypeParameter, KType?>): KType {
  val classifier = classifier
  if (classifier is KTypeParameter) {
    val argument = requireNotNull(typeArguments[classifier]) { "$classifier is not known" }
    return argument.withNullability(argument.isMarkedNullable || isMarkedNullable)
  }
  return (classifier as KClass<*>).createType(
    arguments.map { it.copy(type = it.type?.withArguments(typeArguments)) },
    isMarkedNullable,
  )
}

private val INTEGER_CLASSES = setOf(Int::class, Long::class)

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
  if (valueClass in INTEGER_CLASSES) return mapOf("type" to "integer")
  if (valueClass.isSubclassOf(Number::class)) return mapOf("type" to "number")
  if (valueClass.java.isEnum) return mapOf("type" to "string", "enum" to constantNames(valueClass))
  if (valueClass.isSubclassOf(Collection::class)) {
    return mapOf("type" to "array", "items" to valueSchema(type.arguments.single().type!!))
  }
  if (valueClass.isSubclassOf(Map::class)) return mapOf("type" to "object")
  return outputSchema(type)
}

private fun constantNames(enumClass: KClass<*>): List<String> {
  requireNoJacksonAnnotations(
    enumClass,
    enumClass.annotations +
      enumClass.java.declaredFields.flatMap { it.annotations.toList() } +
      enumClass.java.declaredMethods.flatMap { it.annotations.toList() },
  )
  val values = enumClass.java.enumConstants.map { it as Enum<*> }
  require(values.all { it.name == it.toString() }) { "$enumClass is not written to JSON by its constant names" }
  return values.map { it.name }
}
