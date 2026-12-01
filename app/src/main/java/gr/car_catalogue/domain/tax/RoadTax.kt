package gr.car_catalogue.domain.tax

/*
 * Greek annual road tax estimate for a catalogue car. Pure Kotlin, no Android, so it runs in JUnit.
 *
 * Rules (AADE, ported from VehicleTaskCalculator):
 *  - First registered before TaxConfig.co2From (Nov 2010): flat amount by engine cc; the table is
 *    chosen by registration date (until 2000 / 2001–2005 / 2006–Oct 2010).
 *  - From co2From: g/km CO2 × the rate of its band (one rate for all grams). NEDC values for
 *    registrations up to Dec 2020, WLTP values from Jan 2021.
 *
 * Catalogue specifics (DECISIONS.md):
 *  - Only the registration *year* is known. Outside the cutoff year the month does not matter; in
 *    the cutoff year (2010) the policy decides the method and the result is flagged.
 *  - A missing input gives Unavailable, never a guess.
 */

data class TaxInput(
    val registrationYear: Int,
    val engineCc: Int?,
    val co2Nedc: Int?,
    val co2Wltp: Int?,
    /** Body type name as stored in the catalogue (e.g. "PICKUP"); null if unknown. */
    val bodyType: String? = null,
    /** True for cars without a combustion engine (electric, fuel cell): engine-size tables do not apply. */
    val noCombustionEngine: Boolean = false,
)

enum class TaxMethod { CC, CO2 }

enum class TaxFlag {
    /** Registered in the CO2 cutoff year: the real method depends on the registration month. */
    CUTOFF_YEAR,

    /** At least one value used is marked as not verified against an official source. */
    UNVERIFIED_TARIFF,
}

enum class UnavailableReason {
    YEAR_OUT_OF_RANGE,
    MISSING_CC,
    MISSING_CO2_NEDC,
    MISSING_CO2_WLTP,
    CO2_OUT_OF_RANGE,
    COMMERCIAL_VEHICLE,
    NO_ENGINE_FOR_CC_TABLE,
}

sealed interface TaxResult {
    data class Unavailable(val reason: UnavailableReason) : TaxResult

    sealed interface Estimate : TaxResult {
        val amountCents: Long
        val tableId: String
        val flags: Set<TaxFlag>
        val sourceIds: Set<String>
    }

    data class ByCc(
        val cc: Int,
        val band: CcBand,
        override val tableId: String,
        override val flags: Set<TaxFlag>,
    ) : Estimate {
        override val amountCents: Long get() = band.eur * 100L
        override val sourceIds: Set<String> get() = setOf(band.source)
    }

    data class ByCo2(
        val gramsPerKm: Int,
        val cycle: Cycle,
        val band: Co2Band,
        override val tableId: String,
        override val flags: Set<TaxFlag>,
    ) : Estimate {
        override val amountCents: Long get() = gramsPerKm.toLong() * band.centsPerGram
        override val sourceIds: Set<String> get() = setOf(band.source)
    }
}

class RoadTax(private val cfg: TaxConfig) {

    private fun YearMonth.within(from: YearMonth?, to: YearMonth?): Boolean =
        (from == null || this >= from) && (to == null || this <= to)

    /** Whether a car first registered in [year] is taxed by engine size or by CO2. */
    fun methodFor(year: Int): TaxMethod = when {
        year < cfg.co2From.year -> TaxMethod.CC
        year > cfg.co2From.year -> TaxMethod.CO2
        cfg.co2From.month == 1 -> TaxMethod.CO2
        cfg.policy.cutoffYearMethod == CutoffYearMethod.CC -> TaxMethod.CC
        else -> TaxMethod.CO2
    }

    /** True when [year] is the cutoff year and the estimate depends on the unknown month. */
    fun isCutoffYear(year: Int): Boolean = year == cfg.co2From.year && cfg.co2From.month != 1

    /** Registration month that stands in for the year, consistent with [methodFor]. */
    private fun standInDate(year: Int): YearMonth = when {
        !isCutoffYear(year) -> YearMonth(year, 12)
        methodFor(year) == TaxMethod.CC -> cfg.co2From.previous()
        else -> cfg.co2From
    }

    /** Which CO2 cycle the law uses for [year] (null if the car is taxed by engine size). */
    fun cycleFor(year: Int): Cycle? {
        if (methodFor(year) != TaxMethod.CO2) return null
        val date = standInDate(year)
        return cfg.co2Tables.firstOrNull { date.within(it.from, it.to) }?.cycle
    }

    fun estimate(input: TaxInput, currentYear: Int): TaxResult {
        val year = input.registrationYear
        if (year !in cfg.policy.minYear..currentYear) return TaxResult.Unavailable(UnavailableReason.YEAR_OUT_OF_RANGE)
        if (input.bodyType != null && input.bodyType in cfg.policy.commercialBodyTypes) {
            return TaxResult.Unavailable(UnavailableReason.COMMERCIAL_VEHICLE)
        }
        val date = standInDate(year)
        val flags = buildSet { if (isCutoffYear(year)) add(TaxFlag.CUTOFF_YEAR) }

        return when (methodFor(year)) {
            TaxMethod.CC -> {
                if (input.noCombustionEngine) return TaxResult.Unavailable(UnavailableReason.NO_ENGINE_FOR_CC_TABLE)
                val cc = input.engineCc ?: return TaxResult.Unavailable(UnavailableReason.MISSING_CC)
                if (cc <= 0) return TaxResult.Unavailable(UnavailableReason.MISSING_CC)
                val table = cfg.ccTables.single { date.within(it.from, it.to) }
                val band = table.bands.single { cc >= it.minCc && (it.maxCc == null || cc <= it.maxCc) }
                TaxResult.ByCc(cc, band, table.id, flags + verifyFlag(band.verify))
            }

            TaxMethod.CO2 -> {
                val table = cfg.co2Tables.single { date.within(it.from, it.to) }
                val g = when (table.cycle) {
                    Cycle.NEDC -> input.co2Nedc ?: return TaxResult.Unavailable(UnavailableReason.MISSING_CO2_NEDC)
                    Cycle.WLTP -> input.co2Wltp ?: return TaxResult.Unavailable(UnavailableReason.MISSING_CO2_WLTP)
                }
                if (g !in 0..cfg.policy.maxCo2) return TaxResult.Unavailable(UnavailableReason.CO2_OUT_OF_RANGE)
                val band = table.bands.single { g >= it.minG && (it.maxG == null || g <= it.maxG) }
                TaxResult.ByCo2(g, table.cycle, band, table.id, flags + verifyFlag(band.verify))
            }
        }
    }

    private fun verifyFlag(verify: Boolean): Set<TaxFlag> = if (verify) setOf(TaxFlag.UNVERIFIED_TARIFF) else emptySet()
}
