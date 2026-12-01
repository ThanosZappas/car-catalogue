package gr.car_catalogue.domain.tax

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.File

/** Ported from VehicleTaskCalculator's RoadTaxCalculatorTest, adapted to the catalogue API. */
class RoadTaxTest {

    private val cfg = TaxConfig.parse(File("src/main/assets/tax/gr_road_tax.json").readText())
    private val tax = RoadTax(cfg)
    private val now = 2026

    private fun est(year: Int, cc: Int? = null, nedc: Int? = null, wltp: Int? = null, body: String? = null, ev: Boolean = false) =
        tax.estimate(TaxInput(year, cc, nedc, wltp, body, ev), now)

    private fun ccTax(year: Int, cc: Int): TaxResult.ByCc =
        est(year, cc = cc) as? TaxResult.ByCc ?: throw AssertionError("expected ByCc for $year/$cc, got ${est(year, cc = cc)}")

    private fun co2Tax(year: Int, g: Int): TaxResult.ByCo2 {
        val r = est(year, nedc = g, wltp = g)
        return r as? TaxResult.ByCo2 ?: throw AssertionError("expected ByCo2, got $r")
    }

    private fun unavailable(r: TaxResult): UnavailableReason =
        (r as? TaxResult.Unavailable)?.reason ?: throw AssertionError("expected Unavailable, got $r")

    // --- Cutoffs ---------------------------------------------------------------------------

    @Test
    fun ccTableSelectionByYear() {
        assertEquals("cc_up_to_2000", ccTax(1950, 1400).tableId)
        assertEquals("cc_up_to_2000", ccTax(2000, 1400).tableId)
        assertEquals("cc_2001_2005", ccTax(2001, 1400).tableId)
        assertEquals("cc_2001_2005", ccTax(2005, 1400).tableId)
        assertEquals("cc_2006_2010_10", ccTax(2006, 1400).tableId)
        assertEquals("cc_2006_2010_10", ccTax(2009, 1400).tableId)
    }

    @Test
    fun year2010IsTaxedByCcAndFlagged() {
        // Kostas's M0 decision: all 2010 cars by engine size for now, flagged.
        val r = ccTax(2010, 1400)
        assertEquals("cc_2006_2010_10", r.tableId)
        assertEquals(255_00L, r.amountCents)
        assertTrue(TaxFlag.CUTOFF_YEAR in r.flags)
        assertTrue(tax.isCutoffYear(2010))
        assertEquals(TaxMethod.CC, tax.methodFor(2010))
        assertFalse(tax.isCutoffYear(2009))
        assertFalse(tax.isCutoffYear(2011))
    }

    @Test
    fun year2010WithCo2PolicyUsesNedcAndIsFlagged() {
        val co2Cfg = cfg.copy(policy = cfg.policy.copy(cutoffYearMethod = CutoffYearMethod.CO2))
        val r = RoadTax(co2Cfg).estimate(TaxInput(2010, 1400, 130, null), now) as TaxResult.ByCo2
        assertEquals("co2_nedc", r.tableId)
        assertTrue(TaxFlag.CUTOFF_YEAR in r.flags)
    }

    @Test
    fun nedcUntil2020WltpFrom2021() {
        assertEquals("co2_nedc", co2Tax(2011, 130).tableId)
        assertEquals("co2_nedc", co2Tax(2020, 130).tableId)
        assertEquals("co2_wltp", co2Tax(2021, 130).tableId)
        assertEquals("co2_wltp", co2Tax(2026, 130).tableId)
        assertEquals(Cycle.NEDC, tax.cycleFor(2015))
        assertEquals(Cycle.WLTP, tax.cycleFor(2021))
        assertNull(tax.cycleFor(2009))
        assertNull(tax.cycleFor(2010))
    }

    @Test
    fun noFlagsOutsideCutoffYear() {
        assertTrue(ccTax(2008, 1400).flags.isEmpty())
        assertTrue(co2Tax(2015, 130).flags.isEmpty())
    }

    // --- Band boundaries -------------------------------------------------------------------

    private val ccBoundaries = listOf(
        1 to 0, 300 to 0, 301 to 1, 785 to 1, 786 to 2, 1071 to 2, 1072 to 3, 1357 to 3,
        1358 to 4, 1548 to 4, 1549 to 5, 1738 to 5, 1739 to 6, 1928 to 6, 1929 to 7, 2357 to 7,
        2358 to 8, 3000 to 8, 3001 to 9, 4000 to 9, 4001 to 10, 20_000 to 10,
    )

    private fun checkCcTable(year: Int, expectedEur: List<Int>) {
        for ((cc, idx) in ccBoundaries) {
            assertEquals("year $year, $cc cc", expectedEur[idx] * 100L, ccTax(year, cc).amountCents)
        }
    }

    @Test
    fun ccTableUpTo2000() = checkCcTable(2000, listOf(22, 55, 120, 135, 225, 250, 280, 615, 820, 1025, 1230))

    @Test
    fun ccTable2001To2005() = checkCcTable(2003, listOf(22, 55, 120, 135, 240, 265, 300, 630, 840, 1050, 1260))

    @Test
    fun ccTable2006To2010() = checkCcTable(2008, listOf(22, 55, 120, 135, 255, 280, 320, 690, 920, 1150, 1380))

    private val nedcEdges = listOf(
        0 to 0, 90 to 0, 91 to 90, 100 to 90, 101 to 98, 120 to 98, 121 to 120, 140 to 120,
        141 to 185, 160 to 185, 161 to 245, 180 to 245, 181 to 278, 200 to 278, 201 to 305,
        250 to 305, 251 to 372, 1000 to 372,
    )

    private val wltpEdges = listOf(
        0 to 0, 122 to 0, 123 to 64, 139 to 64, 140 to 70, 166 to 70, 167 to 85, 208 to 85,
        209 to 187, 224 to 187, 225 to 220, 240 to 220, 241 to 250, 260 to 250, 261 to 270,
        280 to 270, 281 to 285, 1000 to 285,
    )

    @Test
    fun nedcBands() {
        for ((g, cents) in nedcEdges) assertEquals("NEDC $g", g.toLong() * cents, co2Tax(2015, g).amountCents)
    }

    @Test
    fun wltpBands() {
        for ((g, cents) in wltpEdges) assertEquals("WLTP $g", g.toLong() * cents, co2Tax(2022, g).amountCents)
    }

    @Test
    fun co2RateAppliesToAllGrams() {
        assertEquals(16_200L, co2Tax(2015, 135).amountCents) // 135 × 1.20
        assertEquals(10_500L, co2Tax(2023, 150).amountCents) // 150 × 0.70
    }

    @Test
    fun theRightCycleValueIsUsed() {
        // Same car with both values: 2019 uses NEDC 110 (× 0.98), 2022 uses WLTP 130 (× 0.64).
        assertEquals(110L * 98, (est(2019, nedc = 110, wltp = 130) as TaxResult.ByCo2).amountCents)
        assertEquals(130L * 64, (est(2022, nedc = 110, wltp = 130) as TaxResult.ByCo2).amountCents)
    }

    @Test
    fun zeroGramsGivesZero() {
        assertEquals(0L, co2Tax(2024, 0).amountCents)
    }

    // --- Unavailable instead of guessing ----------------------------------------------------

    @Test
    fun missingInputsAreUnavailable() {
        assertEquals(UnavailableReason.MISSING_CC, unavailable(est(2005)))
        assertEquals(UnavailableReason.MISSING_CC, unavailable(est(2005, cc = 0)))
        assertEquals(UnavailableReason.MISSING_CO2_NEDC, unavailable(est(2015, wltp = 120)))
        assertEquals(UnavailableReason.MISSING_CO2_WLTP, unavailable(est(2022, nedc = 120)))
    }

    @Test
    fun outOfRange() {
        assertEquals(UnavailableReason.YEAR_OUT_OF_RANGE, unavailable(est(1949, cc = 1400)))
        assertEquals(UnavailableReason.YEAR_OUT_OF_RANGE, unavailable(est(2027, wltp = 100)))
        assertEquals(UnavailableReason.CO2_OUT_OF_RANGE, unavailable(est(2015, nedc = 1001)))
        assertEquals(UnavailableReason.CO2_OUT_OF_RANGE, unavailable(est(2015, nedc = -1)))
    }

    @Test
    fun pickupsAreCommercial() {
        assertEquals(UnavailableReason.COMMERCIAL_VEHICLE, unavailable(est(2015, nedc = 200, body = "PICKUP")))
        assertTrue(est(2015, nedc = 200, body = "SUV") is TaxResult.ByCo2)
    }

    @Test
    fun electricCarsBeforeCutoffAreNotGuessed() {
        assertEquals(UnavailableReason.NO_ENGINE_FOR_CC_TABLE, unavailable(est(2005, cc = 0, ev = true)))
        assertEquals(0L, (est(2022, wltp = 0, ev = true) as TaxResult.ByCo2).amountCents)
    }

    // --- Config integrity ------------------------------------------------------------------

    @Test
    fun ccBandsAreContiguous() {
        for (t in cfg.ccTables) {
            assertEquals(t.id, 0, t.bands.first().minCc)
            assertNull(t.id, t.bands.last().maxCc)
            t.bands.zipWithNext { a, b -> assertEquals(t.id, a.maxCc!! + 1, b.minCc) }
            assertTrue(t.id, t.bands.all { it.eur >= 0 })
        }
    }

    @Test
    fun co2BandsAreContiguousAndRising() {
        for (t in cfg.co2Tables) {
            assertEquals(t.id, 0, t.bands.first().minG)
            assertNull(t.id, t.bands.last().maxG)
            t.bands.zipWithNext { a, b -> assertEquals(t.id, a.maxG!! + 1, b.minG) }
            t.bands.zipWithNext { a, b -> assertTrue(t.id, b.centsPerGram > a.centsPerGram) }
        }
    }

    @Test
    fun allCcTablesShareBandEdges() {
        assertEquals(1, cfg.ccTables.map { t -> t.bands.map { it.minCc to it.maxCc } }.distinct().size)
    }

    @Test
    fun tablesCoverAllDatesWithoutGaps() {
        val cc = cfg.ccTables
        assertNull(cc.first().from)
        cc.zipWithNext { a, b -> assertEquals(a.to!!.next(), b.from) }
        assertEquals(cfg.co2From, cc.last().to!!.next())
        val co2 = cfg.co2Tables
        assertEquals(cfg.co2From, co2.first().from)
        co2.zipWithNext { a, b -> assertEquals(a.to!!.next(), b.from) }
        assertNull(co2.last().to)
    }

    @Test
    fun everyBandHasAKnownSourceAndIsVerified() {
        val bands = cfg.ccTables.flatMap { t -> t.bands.map { it.source to it.verify } } +
            cfg.co2Tables.flatMap { t -> t.bands.map { it.source to it.verify } }
        assertTrue(bands.all { (src, _) -> cfg.source(src) != null })
        assertFalse("unverified tariff present", bands.any { it.second })
    }

    @Test
    fun yearMonthValidation() {
        try {
            YearMonth(2020, 13)
            fail("expected exception")
        } catch (_: IllegalArgumentException) {
        }
        assertEquals(YearMonth(2011, 1), YearMonth(2010, 12).next())
        assertEquals(YearMonth(2010, 10), YearMonth(2010, 11).previous())
        assertEquals(YearMonth(2010, 11), YearMonth.parse("2010-11"))
    }
}
