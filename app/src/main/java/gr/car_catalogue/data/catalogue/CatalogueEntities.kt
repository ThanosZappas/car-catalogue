package gr.car_catalogue.data.catalogue

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Fts4
import androidx.room.FtsOptions
import androidx.room.Index
import androidx.room.PrimaryKey

/*
 * Catalogue schema. Written only by the data pipeline (tools/), read-only in the app.
 *
 * brand 1─n model 1─n generation 1─n variant
 * A variant is one technical version (engine + power + gearbox + drive + body) over a span of model
 * years; the pipeline works per model year and merges consecutive years with identical specs.
 * Trim levels and special editions are not separate cars: they hang off variants via variant_edition.
 *
 * No SQL foreign keys: the file is never written at runtime and the pipeline checks every reference;
 * indexes on the reference columns keep joins fast.
 *
 * Enum-like columns store the Kotlin enum name (see CatalogueEnums.kt).
 */

@Entity(tableName = "model", indices = [Index("brand_id")])
data class ModelEntity(
    /** "toyota/corolla" */
    @PrimaryKey val id: String,
    @ColumnInfo(name = "brand_id") val brandId: String,
    val name: String,
    @ColumnInfo(name = "year_from") val yearFrom: Int,
    @ColumnInfo(name = "year_to") val yearTo: Int,
    @ColumnInfo(name = "variant_count") val variantCount: Int,
    @ColumnInfo(name = "generation_count") val generationCount: Int,
    val popularity: Int,
    /** Model name as car.gr spells it, when it differs from [name]. */
    @ColumnInfo(name = "car_gr_name") val carGrName: String?,
    /** Cover photo (path on the photo host) from the model's most common photo group, if any. */
    @ColumnInfo(name = "image_path") val imagePath: String?,
)

@Entity(tableName = "generation", indices = [Index("model_id")])
data class GenerationEntity(
    /** "toyota/corolla/e210" */
    @PrimaryKey val id: String,
    @ColumnInfo(name = "model_id") val modelId: String,
    @ColumnInfo(name = "brand_id") val brandId: String,
    /** Chassis or generation code ("E210", "W204", "Mk4"); null when no code is known. */
    val code: String?,
    /** Display name, e.g. "Corolla (E210)". */
    val name: String,
    @ColumnInfo(name = "year_from") val yearFrom: Int,
    @ColumnInfo(name = "year_to") val yearTo: Int,
)

@Entity(
    tableName = "variant",
    indices = [
        Index("brand_id"),
        Index("model_id"),
        Index("generation_id"),
        Index("year_from", "year_to"),
        Index("popularity"),
    ],
)
data class VariantEntity(
    /** Stable slug, e.g. "toyota/corolla/e210/1.8-hybrid-hatchback-auto-fwd-2019". */
    @PrimaryKey val id: String,
    @ColumnInfo(name = "brand_id") val brandId: String,
    @ColumnInfo(name = "model_id") val modelId: String,
    @ColumnInfo(name = "generation_id") val generationId: String?,
    /** Display name, e.g. "Corolla 1.8 Hybrid". */
    val name: String,
    @ColumnInfo(name = "year_from") val yearFrom: Int,
    @ColumnInfo(name = "year_to") val yearTo: Int,
    /** Required. 0 only for cars without a combustion engine (electric, fuel cell). */
    @ColumnInfo(name = "engine_cc") val engineCc: Int,
    /** Required. [Fuel] name. */
    val fuel: String,
    /** e.g. "Petrol mild hybrid (48 V)", "Petrol/LPG bi-fuel". */
    @ColumnInfo(name = "fuel_detail") val fuelDetail: String?,
    /** Required. [Transmission] name. */
    val transmission: String,
    /** e.g. "6-speed manual", "e-CVT", "7G-Tronic". */
    val gearbox: String?,
    @ColumnInfo(name = "power_hp") val powerHp: Int?,
    @ColumnInfo(name = "power_kw") val powerKw: Int?,
    /** [Drivetrain] name. */
    val drivetrain: String?,
    /** [BodyType] name. */
    @ColumnInfo(name = "body_type") val bodyType: String?,
    val doors: Int?,
    @ColumnInfo(name = "engine_code") val engineCode: String?,
    /** Combined CO2, g/km, NEDC cycle (Greek tax on 2011–2020 registrations): lowest value seen. */
    @ColumnInfo(name = "co2_nedc") val co2Nedc: Int?,
    /** Highest NEDC value seen (wheel/trim differences); equals [co2Nedc] when only one is known. */
    @ColumnInfo(name = "co2_nedc_max") val co2NedcMax: Int?,
    /** Combined CO2, g/km, WLTP cycle (Greek tax from 2021): lowest value seen. */
    @ColumnInfo(name = "co2_wltp") val co2Wltp: Int?,
    @ColumnInfo(name = "co2_wltp_max") val co2WltpMax: Int?,
    /** Combined consumption, l/100 km. */
    @ColumnInfo(name = "consumption_nedc") val consumptionNedc: Double?,
    @ColumnInfo(name = "consumption_wltp") val consumptionWltp: Double?,
    /** Empty (unladen) mass in kg, without driver. */
    @ColumnInfo(name = "weight_kg") val weightKg: Int?,
    /** How many cars of this variant the main source registered: used to rank common variants first. */
    val popularity: Int,
    /** Everything search should match, normalised by the pipeline (names, codes, editions, aliases). */
    @ColumnInfo(name = "search_text") val searchText: String,
    /** Comma-separated [SourceEntity] ids this record was built from. */
    @ColumnInfo(name = "source_ids") val sourceIds: String,
    /** JSON object: field name → source id, for fields whose source differs from the main one. */
    val provenance: String?,
)

/** Full-text index over [VariantEntity.searchText]. "." and "-" stay inside tokens ("1.8", "c-hr"). */
@Fts4(
    contentEntity = VariantEntity::class,
    tokenizer = FtsOptions.TOKENIZER_UNICODE61,
    tokenizerArgs = ["tokenchars=.-"],
)
@Entity(tableName = "variant_fts")
data class VariantFtsEntity(
    @ColumnInfo(name = "search_text") val searchText: String,
)

/** A trim level ("Luna", "Sol") or special edition ("Nardi Torino"): same car, different equipment. */
@Entity(tableName = "edition", indices = [Index("model_id")])
data class EditionEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "model_id") val modelId: String,
    @ColumnInfo(name = "generation_id") val generationId: String?,
    val name: String,
    /** [EditionKind] name. */
    val kind: String,
    @ColumnInfo(name = "year_from") val yearFrom: Int?,
    @ColumnInfo(name = "year_to") val yearTo: Int?,
    val description: String?,
    @ColumnInfo(name = "source_id") val sourceId: String,
)

@Entity(
    tableName = "variant_edition",
    primaryKeys = ["variant_id", "edition_id"],
    indices = [Index("edition_id")],
)
data class VariantEditionEntity(
    @ColumnInfo(name = "variant_id") val variantId: String,
    @ColumnInfo(name = "edition_id") val editionId: String,
)

/** Where data came from. Shown on the car page; required by the CC BY-SA data licence. */
@Entity(tableName = "source")
data class SourceEntity(
    /** e.g. "eea-co2-2019", "wikidata", "wikipedia-en" */
    @PrimaryKey val id: String,
    val name: String,
    val url: String,
    val license: String?,
    /** ISO date the source was read. */
    val retrieved: String,
)

/** One photo per generation (and body style where it differs). Files live on remote storage. */
@Entity(tableName = "image", indices = [Index("generation_id")])
data class ImageEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "generation_id") val generationId: String,
    /** [BodyType] name, or null if the photo stands for the whole generation. */
    @ColumnInfo(name = "body_type") val bodyType: String?,
    /** Path relative to the image base URL in config. */
    val path: String,
    val width: Int,
    val height: Int,
    val author: String?,
    val license: String?,
    @ColumnInfo(name = "license_url") val licenseUrl: String?,
    /** Page the photo was taken from (e.g. its Wikimedia Commons file page). */
    @ColumnInfo(name = "source_url") val sourceUrl: String,
)

/** Key/value facts about the bundled data set (counts, build date). */
@Entity(tableName = "meta")
data class MetaEntity(
    @PrimaryKey val key: String,
    val value: String,
)
