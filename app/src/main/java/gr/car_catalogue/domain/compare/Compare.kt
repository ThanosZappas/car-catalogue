package gr.car_catalogue.domain.compare

import gr.car_catalogue.data.catalogue.VariantEntity
import gr.car_catalogue.domain.tax.Cycle
import gr.car_catalogue.domain.tax.TaxResult
import gr.car_catalogue.domain.tax.TaxService

/** Which way is better for a compared value; NONE = a fact, not a ranking (gearbox, body...). */
enum class Better { HIGHER, LOWER, NONE }

enum class Row { YEARS, ENGINE, FUEL, POWER, GEARBOX, DRIVE, BODY, CO2, CONSUMPTION, WEIGHT, TAX }

/** One compare row. [a]/[b] are numbers for ranked rows (null = unknown); [winner] is 0, 1 or null. */
data class CompareRow(val row: Row, val better: Better, val a: Double?, val b: Double?, val unitNote: String? = null) {
    val winner: Int?
        get() {
            if (better == Better.NONE || a == null || b == null || a == b) return null
            val aWins = if (better == Better.HIGHER) a > b else a < b
            return if (aWins) 0 else 1
        }
}

/**
 * Builds the ranked rows for two cars. CO2 and consumption are only compared within the same test
 * cycle (WLTP if both have it, otherwise NEDC); the cycle is returned in [CompareRow.unitNote].
 * Tax uses each car's default registration year and the lower end of its estimate.
 */
fun rankedRows(a: VariantEntity, b: VariantEntity, tax: TaxService): List<CompareRow> {
    val co2Cycle = when {
        a.co2Wltp != null && b.co2Wltp != null -> Cycle.WLTP
        a.co2Nedc != null && b.co2Nedc != null -> Cycle.NEDC
        else -> null
    }
    val consCycle = when {
        a.consumptionWltp != null && b.consumptionWltp != null -> Cycle.WLTP
        a.consumptionNedc != null && b.consumptionNedc != null -> Cycle.NEDC
        else -> null
    }
    fun co2(v: VariantEntity) = when (co2Cycle) { Cycle.WLTP -> v.co2Wltp; Cycle.NEDC -> v.co2Nedc; null -> null }?.toDouble()
    fun cons(v: VariantEntity) = when (consCycle) { Cycle.WLTP -> v.consumptionWltp; Cycle.NEDC -> v.consumptionNedc; null -> null }
    fun taxCents(v: VariantEntity) = (tax.estimate(v, tax.defaultYear(v)).low as? TaxResult.Estimate)?.amountCents?.toDouble()
    return listOf(
        CompareRow(Row.POWER, Better.HIGHER, a.powerHp?.toDouble(), b.powerHp?.toDouble()),
        CompareRow(Row.CO2, Better.LOWER, co2(a), co2(b), co2Cycle?.name),
        CompareRow(Row.CONSUMPTION, Better.LOWER, cons(a), cons(b), consCycle?.name),
        CompareRow(Row.WEIGHT, Better.LOWER, a.weightKg?.toDouble(), b.weightKg?.toDouble()),
        CompareRow(Row.TAX, Better.LOWER, taxCents(a), taxCents(b)),
    )
}
