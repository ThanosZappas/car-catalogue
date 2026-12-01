package gr.car_catalogue.data.catalogue

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/** One car brand. Brands come from tools/config/brands.json, so adding one needs no code change. */
@Entity(tableName = "brand")
data class BrandEntity(
    /** Stable slug, e.g. "mercedes-benz". */
    @PrimaryKey val id: String,
    val name: String,
    val country: String,
    @ColumnInfo(name = "sort_order") val sortOrder: Int,
    /** Path of the bundled logo under assets/, or null to show a monogram. */
    @ColumnInfo(name = "logo_asset") val logoAsset: String?,
    /** How car.gr spells the brand in its search URLs ("mercedes" for Mercedes-Benz). */
    @ColumnInfo(name = "car_gr_slug") val carGrSlug: String,
    /** False when car.gr has no reliable per-model search page for this brand (link to the brand page instead). */
    @ColumnInfo(name = "car_gr_model_pages") val carGrModelPages: Boolean,
)

@Dao
interface BrandDao {
    @Query("SELECT * FROM brand ORDER BY name COLLATE NOCASE")
    fun observeAll(): Flow<List<BrandEntity>>

    @Query("SELECT * FROM brand WHERE id = :id")
    suspend fun get(id: String): BrandEntity?
}
