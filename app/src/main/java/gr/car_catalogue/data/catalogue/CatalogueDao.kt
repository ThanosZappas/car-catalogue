package gr.car_catalogue.data.catalogue

import androidx.paging.PagingSource
import androidx.room.Dao
import androidx.room.Query
import androidx.room.RawQuery
import androidx.sqlite.db.SupportSQLiteQuery
import kotlinx.coroutines.flow.Flow

@Dao
interface CatalogueDao {

    @RawQuery(observedEntities = [VariantEntity::class, BrandEntity::class, ModelEntity::class])
    fun search(query: SupportSQLiteQuery): PagingSource<Int, VariantRow>

    @RawQuery
    suspend fun count(query: SupportSQLiteQuery): Int

    @RawQuery
    suspend fun searchList(query: SupportSQLiteQuery): List<VariantRow>

    @Query("SELECT * FROM model WHERE brand_id = :brandId ORDER BY name COLLATE NOCASE")
    fun modelsOfBrand(brandId: String): Flow<List<ModelEntity>>

    @Query("SELECT * FROM model ORDER BY popularity DESC LIMIT :limit")
    fun popularModels(limit: Int): Flow<List<ModelEntity>>

    @Query("SELECT * FROM model WHERE id = :id")
    suspend fun model(id: String): ModelEntity?

    @Query(
        """SELECT v.id, v.name, v.brand_id, b.name AS brand_name, m.name AS model_name, v.year_from, v.year_to,
                  v.engine_cc, v.fuel, v.transmission, v.gearbox, v.power_hp, v.drivetrain, v.body_type,
                  (SELECT i.path FROM image i WHERE i.generation_id = v.generation_id LIMIT 1) AS image_path
           FROM variant v JOIN brand b ON b.id = v.brand_id JOIN model m ON m.id = v.model_id
           WHERE v.model_id = :modelId
           ORDER BY v.year_to DESC, v.year_from DESC, v.popularity DESC"""
    )
    fun variantsOfModel(modelId: String): Flow<List<VariantRow>>

    @Query(
        """SELECT v.id, v.name, v.brand_id, b.name AS brand_name, m.name AS model_name, v.year_from, v.year_to,
                  v.engine_cc, v.fuel, v.transmission, v.gearbox, v.power_hp, v.drivetrain, v.body_type,
                  (SELECT i.path FROM image i WHERE i.generation_id = v.generation_id LIMIT 1) AS image_path
           FROM variant v JOIN brand b ON b.id = v.brand_id JOIN model m ON m.id = v.model_id
           WHERE v.id IN (:ids)"""
    )
    suspend fun variantRows(ids: List<String>): List<VariantRow>

    @Query("SELECT * FROM variant WHERE id = :id")
    suspend fun variant(id: String): VariantEntity?

    @Query("SELECT * FROM variant WHERE id IN (:ids)")
    suspend fun variants(ids: List<String>): List<VariantEntity>

    @Query(
        """SELECT e.* FROM edition e JOIN variant_edition ve ON ve.edition_id = e.id
           WHERE ve.variant_id = :variantId ORDER BY e.kind DESC, e.year_from, e.name"""
    )
    suspend fun editionsOfVariant(variantId: String): List<EditionEntity>

    @Query("SELECT * FROM source WHERE id IN (:ids)")
    suspend fun sources(ids: List<String>): List<SourceEntity>

    @Query(
        """SELECT * FROM image WHERE generation_id = :generationId
           ORDER BY (body_type = :bodyType) DESC, (body_type IS NULL) DESC LIMIT 1"""
    )
    suspend fun imageFor(generationId: String, bodyType: String?): ImageEntity?

    @Query("SELECT value FROM meta WHERE `key` = :key")
    suspend fun meta(key: String): String?
}
