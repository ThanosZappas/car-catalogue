package gr.car_catalogue.data.catalogue

import androidx.room.Dao
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface CatalogueDao {

    @Query("SELECT * FROM model WHERE brand_id = :brandId ORDER BY name COLLATE NOCASE")
    fun modelsOfBrand(brandId: String): Flow<List<ModelEntity>>

    @Query("SELECT * FROM model WHERE id = :id")
    suspend fun model(id: String): ModelEntity?

    @Query("SELECT * FROM generation WHERE model_id = :modelId ORDER BY year_from, name")
    fun generationsOfModel(modelId: String): Flow<List<GenerationEntity>>

    @Query("SELECT * FROM generation WHERE id = :id")
    suspend fun generation(id: String): GenerationEntity?

    @Query(
        """SELECT * FROM variant WHERE model_id = :modelId
           ORDER BY year_from DESC, name COLLATE NOCASE, power_hp"""
    )
    fun variantsOfModel(modelId: String): Flow<List<VariantEntity>>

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
