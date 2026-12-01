package gr.car_catalogue.data.catalogue

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

/** The pipeline's allowed values (tools/config/vocab.json) must match the app's enums exactly. */
class VocabularyTest {

    private val vocab = Json.parseToJsonElement(File("../tools/config/vocab.json").readText()).jsonObject

    private fun names(key: String) = vocab.getValue(key).jsonArray.map { it.jsonPrimitive.content }

    @Test
    fun enumsMatchPipelineVocabulary() {
        assertEquals(Fuel.entries.map { it.name }, names("fuel"))
        assertEquals(Transmission.entries.map { it.name }, names("transmission"))
        assertEquals(Drivetrain.entries.map { it.name }, names("drivetrain"))
        assertEquals(BodyType.entries.map { it.name }, names("body_type"))
        assertEquals(EditionKind.entries.map { it.name }, names("edition_kind"))
    }
}
