package gr.car_catalogue.data.catalogue

import androidx.room.ColumnInfo
import androidx.sqlite.db.SimpleSQLiteQuery

/** Everything the search screen can filter on. Empty sets and null bounds mean "any". */
data class SearchFilters(
    val brandIds: Set<String> = emptySet(),
    val yearFrom: Int = MIN_YEAR,
    val yearTo: Int = MAX_YEAR,
    val fuels: Set<Fuel> = emptySet(),
    val transmissions: Set<Transmission> = emptySet(),
    val bodies: Set<BodyType> = emptySet(),
    val drivetrains: Set<Drivetrain> = emptySet(),
    val ccMin: Int? = null,
    val ccMax: Int? = null,
    val hpMin: Int? = null,
    val hpMax: Int? = null,
) {
    val activeCount: Int
        get() = listOf(
            brandIds.isNotEmpty(), yearFrom != MIN_YEAR || yearTo != MAX_YEAR, fuels.isNotEmpty(),
            transmissions.isNotEmpty(), bodies.isNotEmpty(), drivetrains.isNotEmpty(),
            ccMin != null || ccMax != null, hpMin != null || hpMax != null,
        ).count { it }

    companion object {
        const val MIN_YEAR = 1990
        const val MAX_YEAR = 2026
        const val CC_MAX = 6500
        const val HP_MAX = 700
    }
}

enum class SortOrder { POPULAR, NEWEST, NAME, POWER }

/** One row of a result list: just what a list card shows. */
data class VariantRow(
    val id: String,
    val name: String,
    @ColumnInfo(name = "brand_id") val brandId: String,
    @ColumnInfo(name = "brand_name") val brandName: String,
    @ColumnInfo(name = "model_name") val modelName: String,
    @ColumnInfo(name = "year_from") val yearFrom: Int,
    @ColumnInfo(name = "year_to") val yearTo: Int,
    @ColumnInfo(name = "engine_cc") val engineCc: Int,
    val fuel: String,
    val transmission: String,
    val gearbox: String?,
    @ColumnInfo(name = "power_hp") val powerHp: Int?,
    val drivetrain: String?,
    @ColumnInfo(name = "body_type") val bodyType: String?,
    @ColumnInfo(name = "image_path") val imagePath: String?,
)

/** Builds the search SQL. Pure Kotlin so it is unit-tested on the JVM. */
object SearchSql {

    private const val COLUMNS = """v.id, v.name, v.brand_id, b.name AS brand_name, m.name AS model_name,
        v.year_from, v.year_to, v.engine_cc, v.fuel, v.transmission, v.gearbox, v.power_hp, v.drivetrain, v.body_type,
        (SELECT i.path FROM image i WHERE i.generation_id = v.generation_id LIMIT 1) AS image_path"""

    /**
     * Turns free text into an FTS4 MATCH expression: every word must match as a prefix
     * ("coro 1.8 hyb" -> "coro*" "1.8*" "hyb*"). Quotes keep FTS operators in user text inert.
     */
    fun ftsExpression(text: String): String? {
        val words = text.lowercase()
            .split(Regex("[\\s,;/()]+"))
            .map { it.replace("\"", "").replace("*", "").trim('.', ':', '+') }
            .filter { it.isNotBlank() }
        if (words.isEmpty()) return null
        return words.joinToString(" ") { "\"$it*\"" }
    }

    fun rows(text: String, f: SearchFilters, sort: SortOrder, limit: Int? = null): SimpleSQLiteQuery {
        val (where, args) = where(text, f)
        val order = when (sort) {
            SortOrder.POPULAR -> "v.popularity DESC, v.year_to DESC, v.name"
            SortOrder.NEWEST -> "v.year_to DESC, v.year_from DESC, v.popularity DESC"
            SortOrder.NAME -> "b.name, v.name, v.year_from"
            SortOrder.POWER -> "v.power_hp IS NULL, v.power_hp DESC, v.popularity DESC"
        }
        return SimpleSQLiteQuery(
            "SELECT $COLUMNS FROM variant v JOIN brand b ON b.id = v.brand_id JOIN model m ON m.id = v.model_id" +
                " $where ORDER BY $order" + (limit?.let { " LIMIT $it" } ?: ""),
            args.toTypedArray(),
        )
    }

    fun count(text: String, f: SearchFilters): SimpleSQLiteQuery {
        val (where, args) = where(text, f)
        return SimpleSQLiteQuery("SELECT COUNT(*) FROM variant v $where", args.toTypedArray())
    }

    internal fun where(text: String, f: SearchFilters): Pair<String, List<Any>> {
        val clauses = mutableListOf<String>()
        val args = mutableListOf<Any>()
        ftsExpression(text)?.let {
            clauses += "v.rowid IN (SELECT docid FROM variant_fts WHERE variant_fts MATCH ?)"
            args += it
        }
        fun inSet(column: String, values: Collection<String>) {
            if (values.isEmpty()) return
            clauses += "$column IN (${values.joinToString(",") { "?" }})"
            args.addAll(values.sorted())
        }
        inSet("v.brand_id", f.brandIds)
        inSet("v.fuel", f.fuels.map { it.name })
        inSet("v.transmission", f.transmissions.map { it.name })
        inSet("v.body_type", f.bodies.map { it.name })
        inSet("v.drivetrain", f.drivetrains.map { it.name })
        if (f.yearFrom != SearchFilters.MIN_YEAR || f.yearTo != SearchFilters.MAX_YEAR) {
            clauses += "v.year_to >= ? AND v.year_from <= ?"
            args += f.yearFrom
            args += f.yearTo
        }
        f.ccMin?.let { clauses += "v.engine_cc >= ?"; args += it }
        f.ccMax?.let { clauses += "v.engine_cc <= ?"; args += it }
        f.hpMin?.let { clauses += "v.power_hp >= ?"; args += it }
        f.hpMax?.let { clauses += "v.power_hp <= ?"; args += it }
        val where = if (clauses.isEmpty()) "" else "WHERE " + clauses.joinToString(" AND ")
        return where to args
    }
}
