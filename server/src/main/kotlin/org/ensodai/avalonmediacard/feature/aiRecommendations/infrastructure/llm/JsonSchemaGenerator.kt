package org.ensodai.avalonmediacard.feature.aiRecommendations.infrastructure.llm

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.descriptors.SerialKind
import kotlinx.serialization.descriptors.StructureKind
import kotlinx.serialization.descriptors.elementNames
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

private const val TYPE_KEY = "type"

private val PRIMITIVE_SCHEMA_TYPES: Map<SerialKind, String> = mapOf(
    PrimitiveKind.STRING to "string",
    PrimitiveKind.INT to "integer",
    PrimitiveKind.LONG to "integer",
    PrimitiveKind.SHORT to "integer",
    PrimitiveKind.BYTE to "integer",
    PrimitiveKind.DOUBLE to "number",
    PrimitiveKind.FLOAT to "number",
    PrimitiveKind.BOOLEAN to "boolean"
)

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
        val primitiveType = PRIMITIVE_SCHEMA_TYPES[descriptor.kind]
        return when {
            primitiveType != null -> primitive(primitiveType)
            descriptor.kind == SerialKind.ENUM -> enumSchema(descriptor)
            descriptor.kind == StructureKind.LIST -> arraySchema(descriptor)
            descriptor.kind == StructureKind.CLASS -> objectSchema(descriptor)
            else -> throw UnsupportedOperationException(
                "Unsupported kind ${descriptor.kind} for ${descriptor.serialName}"
            )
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
        val properties = LinkedHashMap<String, JsonElement>()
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
