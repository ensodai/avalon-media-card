package org.ensodai.avalonmediacard.feature.aiRecommendations.infrastructure.llm

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.descriptors.SerialKind
import kotlinx.serialization.descriptors.StructureKind
import kotlinx.serialization.descriptors.elementNames
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

private const val TYPE_KEY = "type"

/**
 * Builds a cross-provider JSON Schema subset (Gemini + OpenRouter strict mode) from a kotlinx.serialization
 * descriptor: root is an object, every property is required, additionalProperties=false, no nullable types.
 * Property order follows declaration order, so reasoning fields stay ahead of verdict fields.
 */
@OptIn(ExperimentalSerializationApi::class)
object JsonSchemaGenerator {

    fun fromDescriptor(descriptor: SerialDescriptor): JsonObject {
        require(!descriptor.isNullable) { "Nullable schema is not supported: ${descriptor.serialName}" }
        if (descriptor.isInline) {
            return fromDescriptor(descriptor.getElementDescriptor(0))
        }
        return when (descriptor.kind) {
            PrimitiveKind.STRING -> primitive("string")
            PrimitiveKind.INT, PrimitiveKind.LONG, PrimitiveKind.SHORT, PrimitiveKind.BYTE -> primitive("integer")
            PrimitiveKind.DOUBLE, PrimitiveKind.FLOAT -> primitive("number")
            PrimitiveKind.BOOLEAN -> primitive("boolean")
            SerialKind.ENUM -> enumSchema(descriptor)
            StructureKind.LIST -> arraySchema(descriptor)
            StructureKind.CLASS -> objectSchema(descriptor)
            else -> throw IllegalArgumentException("Unsupported kind ${descriptor.kind} for ${descriptor.serialName}")
        }
    }

    private fun primitive(type: String): JsonObject =
        JsonObject(mapOf(TYPE_KEY to JsonPrimitive(type)))

    private fun enumSchema(descriptor: SerialDescriptor): JsonObject = JsonObject(
        mapOf(
            TYPE_KEY to JsonPrimitive("string"),
            "enum" to JsonArray(descriptor.elementNames.map { JsonPrimitive(it) }.toList())
        )
    )

    private fun arraySchema(descriptor: SerialDescriptor): JsonObject = JsonObject(
        mapOf(
            TYPE_KEY to JsonPrimitive("array"),
            "items" to fromDescriptor(descriptor.getElementDescriptor(0))
        )
    )

    private fun objectSchema(descriptor: SerialDescriptor): JsonObject {
        val names = descriptor.elementNames.toList()
        val properties = LinkedHashMap<String, kotlinx.serialization.json.JsonElement>()
        names.forEachIndexed { index, name ->
            properties[name] = fromDescriptor(descriptor.getElementDescriptor(index))
        }
        return JsonObject(
            mapOf(
                TYPE_KEY to JsonPrimitive("object"),
                "properties" to JsonObject(properties),
                "required" to JsonArray(names.map { JsonPrimitive(it) }),
                "additionalProperties" to JsonPrimitive(false)
            )
        )
    }
}
