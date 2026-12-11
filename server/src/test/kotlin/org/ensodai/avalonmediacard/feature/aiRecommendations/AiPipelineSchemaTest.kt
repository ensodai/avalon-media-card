package org.ensodai.avalonmediacard.feature.aiRecommendations

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.AuditOutput
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.ClusteringOutput
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.CriticOutput
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.DecomposerOutput
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.LatentProfileOutput
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.PitchOutput
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.RankerOutput
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.ResearcherOutput
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.StrategistOutput
import org.ensodai.avalonmediacard.feature.aiRecommendations.infrastructure.llm.JsonSchemaGenerator

class AiPipelineSchemaTest {

    private val allStageSerializers: List<KSerializer<*>> = listOf(
        DecomposerOutput.serializer(),
        ClusteringOutput.serializer(),
        LatentProfileOutput.serializer(),
        StrategistOutput.serializer(),
        ResearcherOutput.serializer(),
        CriticOutput.serializer(),
        RankerOutput.serializer(),
        PitchOutput.serializer(),
        AuditOutput.serializer()
    )

    @Test
    fun `every stage schema is a strict object with all properties required`() {
        allStageSerializers.forEach { serializer ->
            val schema = JsonSchemaGenerator.fromDescriptor(serializer.descriptor)
            assertStrict(schema, serializer.descriptor.serialName)
        }
    }

    @Test
    fun `critic verdict is declared after its reasoning fields`() {
        val schema = JsonSchemaGenerator.fromDescriptor(CriticOutput.serializer().descriptor)
        val itemSchema = schema.getValue("properties").jsonObject
            .getValue("items").jsonObject
            .getValue("items").jsonObject
        val keys = itemSchema.getValue("properties").jsonObject.keys.toList()
        assertTrue(keys.indexOf("factCheckAgainstTmdb") < keys.indexOf("devilsAdvocateAttack"))
        assertTrue(keys.indexOf("devilsAdvocateAttack") < keys.indexOf("atomicScores"))
        assertEquals("verdict", keys.last())
    }

    @Test
    fun `enum values are exported as string enum`() {
        val schema = JsonSchemaGenerator.fromDescriptor(RankerOutput.serializer().descriptor)
        val slot = schema.getValue("properties").jsonObject
            .getValue("picks").jsonObject
            .getValue("items").jsonObject
            .getValue("properties").jsonObject
            .getValue("slotCategory").jsonObject
        assertEquals("string", slot.getValue("type").jsonPrimitive.content)
        val values = slot.getValue("enum").jsonArray.map { it.jsonPrimitive.content }
        assertTrue("EXACT_NERVE_HIT" in values && "CLEVER_INVERSION" in values)
    }

    private fun assertStrict(schema: JsonObject, path: String) {
        when (schema.getValue("type").jsonPrimitive.content) {
            "object" -> {
                val properties = schema.getValue("properties").jsonObject
                val required = schema.getValue("required").jsonArray.map { it.jsonPrimitive.content }
                assertEquals(properties.keys.toList(), required, "required must list every property at $path")
                assertFalse(
                    schema.getValue("additionalProperties").jsonPrimitive.boolean,
                    "additionalProperties at $path"
                )
                properties.forEach { (name, child) -> assertStrict(child.jsonObject, "$path.$name") }
            }

            "array" -> assertStrict(schema.getValue("items").jsonObject, "$path[]")
            else -> assertTrue(schema.containsKey("type"))
        }
    }
}
