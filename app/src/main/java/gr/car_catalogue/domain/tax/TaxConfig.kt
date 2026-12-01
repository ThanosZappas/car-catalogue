package gr.car_catalogue.domain.tax

import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.Json

/*
 * Tariff data for the Greek passenger-car road tax (τέλος κυκλοφορίας), loaded from the versioned
 * file assets/tax/gr_road_tax.json. Ported from Kostas's VehicleTaskCalculator (TariffConfig.kt).
 * Every band names the source it was taken from; `verify = true` would mean "not checked against an
 * official source" and the UI must then warn.
 */

/** Calendar month. Own type because java.time.YearMonth needs API 26+ desugaring in JVM tests. */
@Serializable(with = YearMonthSerializer::class)
data class YearMonth(val year: Int, val month: Int) : Comparable<YearMonth> {
    init {
        require(month in 1..12) { "month must be 1..12, was $month" }
    }

    override fun compareTo(other: YearMonth): Int =
        compareValuesBy(this, other, YearMonth::year, YearMonth::month)

    fun next(): YearMonth = if (month == 12) YearMonth(year + 1, 1) else YearMonth(year, month + 1)

    fun previous(): YearMonth = if (month == 1) YearMonth(year - 1, 12) else YearMonth(year, month - 1)

    override fun toString(): String = "%04d-%02d".format(year, month)

    companion object {
        fun parse(s: String): YearMonth {
            val (y, m) = s.split('-').map { it.toInt() }
            return YearMonth(y, m)
        }
    }
}

object YearMonthSerializer : KSerializer<YearMonth> {
    override val descriptor = PrimitiveSerialDescriptor("YearMonth", PrimitiveKind.STRING)
    override fun serialize(encoder: Encoder, value: YearMonth) = encoder.encodeString(value.toString())
    override fun deserialize(decoder: Decoder): YearMonth = YearMonth.parse(decoder.decodeString())
}

@Serializable
data class TaxSource(
    val id: String,
    val title: String,
    val url: String,
    val read: String,
    val rechecked: String? = null,
)

/** Flat amount for engines from [minCc] to [maxCc] cm³ inclusive; [maxCc] = null means no upper limit. */
@Serializable
data class CcBand(
    val minCc: Int,
    val maxCc: Int?,
    val eur: Int,
    val source: String,
    val verify: Boolean = false,
)

/** EUR-cent rate per g/km for emissions from [minG] to [maxG] inclusive; [maxG] = null means no upper limit. */
@Serializable
data class Co2Band(
    val minG: Int,
    val maxG: Int?,
    val centsPerGram: Int,
    val source: String,
    val verify: Boolean = false,
)

enum class Cycle { NEDC, WLTP }

/** Registration window [from, to] inclusive; null means unbounded on that side. */
@Serializable
data class CcTable(
    val id: String,
    val from: YearMonth?,
    val to: YearMonth?,
    val bands: List<CcBand>,
)

@Serializable
data class Co2Table(
    val id: String,
    val cycle: Cycle,
    val from: YearMonth?,
    val to: YearMonth?,
    val bands: List<Co2Band>,
)

/** How to estimate a car registered in the cutoff year when the month is unknown. */
enum class CutoffYearMethod { CC, CO2 }

/** App choices, not law. */
@Serializable
data class TaxPolicy(
    val cutoffYearMethod: CutoffYearMethod,
    /** Body types usually registered as trucks in Greece (taxed by weight, not covered). */
    val commercialBodyTypes: List<String>,
    val minYear: Int,
    val maxCo2: Int,
)

@Serializable
data class TaxConfig(
    val formatVersion: Int,
    val id: String,
    val version: String,
    val currency: String,
    val sources: List<TaxSource>,
    /** First month taxed by CO2 instead of engine size. */
    val co2From: YearMonth,
    val policy: TaxPolicy,
    val ccTables: List<CcTable>,
    val co2Tables: List<Co2Table>,
) {
    fun source(id: String): TaxSource? = sources.firstOrNull { it.id == id }

    companion object {
        const val ASSET_PATH = "tax/gr_road_tax.json"
        const val SUPPORTED_FORMAT = 1

        private val json = Json { ignoreUnknownKeys = true }

        fun parse(text: String): TaxConfig {
            val cfg = json.decodeFromString<TaxConfig>(text)
            require(cfg.formatVersion == SUPPORTED_FORMAT) { "Unsupported tax config format ${cfg.formatVersion}" }
            return cfg
        }
    }
}
