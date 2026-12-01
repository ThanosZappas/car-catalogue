package gr.car_catalogue.domain.compare

import gr.car_catalogue.data.catalogue.VariantEntity
import gr.car_catalogue.domain.tax.TaxConfig
import gr.car_catalogue.domain.tax.TaxService
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.File

class CompareTest {

    private val tax = TaxService(TaxConfig.parse(File("src/main/assets/tax/gr_road_tax.json").readText()), currentYear = 2026)

    private fun car(
        id: String, hp: Int?, nedc: Int? = null, wltp: Int? = null, consN: Double? = null, consW: Double? = null,
        kg: Int? = null, from: Int = 2019, to: Int = 2023, cc: Int = 1798,
    ) = VariantEntity(
        id = id, brandId = "b", modelId = "b/m", generationId = null, name = id, yearFrom = from, yearTo = to,
        engineCc = cc, fuel = "PETROL", fuelDetail = null, transmission = "MANUAL", gearbox = null, powerHp = hp,
        powerKw = null, drivetrain = null, bodyType = null, doors = null, engineCode = null, co2Nedc = nedc,
        co2NedcMax = nedc, co2Wltp = wltp, co2WltpMax = wltp, consumptionNedc = consN, consumptionWltp = consW,
        weightKg = kg, popularity = 1, searchText = id, sourceIds = "rdw", provenance = null,
    )

    private fun row(rows: List<CompareRow>, r: Row) = rows.single { it.row == r }

    @Test
    fun higherPowerAndLowerEverythingElseWins() {
        val rows = rankedRows(
            car("a", hp = 122, wltp = 101, consW = 4.5, kg = 1380),
            car("b", hp = 184, wltp = 108, consW = 4.7, kg = 1460),
            tax,
        )
        assertEquals(1, row(rows, Row.POWER).winner)
        assertEquals(0, row(rows, Row.CO2).winner)
        assertEquals("WLTP", row(rows, Row.CO2).unitNote)
        assertEquals(0, row(rows, Row.CONSUMPTION).winner)
        assertEquals(0, row(rows, Row.WEIGHT).winner)
    }

    @Test
    fun tiesAndUnknownsHaveNoWinner() {
        val rows = rankedRows(car("a", hp = 100, kg = 1200), car("b", hp = 100, kg = null), tax)
        assertNull(row(rows, Row.POWER).winner)
        assertNull(row(rows, Row.WEIGHT).winner)
    }

    @Test
    fun co2IsOnlyComparedWithinOneCycle() {
        val rows = rankedRows(car("a", hp = 1, nedc = 90), car("b", hp = 1, wltp = 120), tax)
        assertNull(row(rows, Row.CO2).a)
        assertNull(row(rows, Row.CO2).winner)
        val nedc = rankedRows(car("a", hp = 1, nedc = 90, wltp = 130), car("b", hp = 1, nedc = 110), tax)
        assertEquals("NEDC", row(nedc, Row.CO2).unitNote)
        assertEquals(0, row(nedc, Row.CO2).winner)
    }

    @Test
    fun cheaperTaxWins() {
        // 2023 registrations: WLTP 101 g/km -> 0 EUR, 150 g/km -> 105 EUR.
        val rows = rankedRows(car("a", hp = 1, wltp = 101), car("b", hp = 1, wltp = 150), tax)
        assertEquals(0, row(rows, Row.TAX).winner)
        assertEquals(10_500.0, row(rows, Row.TAX).b!!, 0.0)
    }
}
