package gr.car_catalogue.domain.tax

import android.content.Context
import gr.car_catalogue.data.catalogue.Fuel
import gr.car_catalogue.data.catalogue.VariantEntity
import gr.car_catalogue.data.catalogue.enumOrNull
import java.util.Calendar

/**
 * Road-tax estimates for catalogue cars. CO2 is stored as a range (lowest and highest value seen),
 * so the estimate is a range too; [high] is null when both ends give the same result.
 */
data class TaxEstimate(
    val registrationYear: Int,
    val low: TaxResult,
    val high: TaxResult?,
)

class TaxService(val config: TaxConfig, private val currentYear: Int = Calendar.getInstance().get(Calendar.YEAR)) {

    private val engine = RoadTax(config)

    fun cycleFor(year: Int): Cycle? = engine.cycleFor(year)

    fun yearsFor(v: VariantEntity): IntRange = v.yearFrom..minOf(v.yearTo, currentYear)

    fun defaultYear(v: VariantEntity): Int = minOf(v.yearTo, currentYear)

    fun estimate(v: VariantEntity, registrationYear: Int): TaxEstimate {
        val noEngine = enumOrNull<Fuel>(v.fuel)?.combustion == false
        fun input(nedc: Int?, wltp: Int?) = TaxInput(
            registrationYear = registrationYear,
            engineCc = v.engineCc,
            co2Nedc = nedc,
            co2Wltp = wltp,
            bodyType = v.bodyType,
            noCombustionEngine = noEngine,
        )
        val low = engine.estimate(input(v.co2Nedc, v.co2Wltp), currentYear)
        val high = engine.estimate(input(v.co2NedcMax ?: v.co2Nedc, v.co2WltpMax ?: v.co2Wltp), currentYear)
        val distinct = (low as? TaxResult.Estimate)?.amountCents != (high as? TaxResult.Estimate)?.amountCents
        return TaxEstimate(registrationYear, low, if (distinct && high is TaxResult.Estimate) high else null)
    }

    companion object {
        fun load(context: Context): TaxService =
            TaxService(TaxConfig.parse(context.assets.open(TaxConfig.ASSET_PATH).bufferedReader().use { it.readText() }))
    }
}
