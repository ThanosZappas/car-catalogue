package gr.car_catalogue.data.catalogue

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

/**
 * Read-only catalogue, copied from the APK on first run. Its schema is exported to app/schemas/,
 * and the Python pipeline in tools/ creates the asset database from that exported schema, so the
 * two can never drift apart.
 */
@Database(
    entities = [
        BrandEntity::class,
        ModelEntity::class,
        GenerationEntity::class,
        VariantEntity::class,
        VariantFtsEntity::class,
        EditionEntity::class,
        VariantEditionEntity::class,
        SourceEntity::class,
        ImageEntity::class,
        MetaEntity::class,
    ],
    version = CatalogueDatabase.VERSION,
    exportSchema = true,
)
abstract class CatalogueDatabase : RoomDatabase() {

    abstract fun brandDao(): BrandDao

    abstract fun catalogueDao(): CatalogueDao

    companion object {
        const val VERSION = 1

        fun open(context: Context): CatalogueDatabase =
            Room.databaseBuilder(context, CatalogueDatabase::class.java, CatalogueInstaller.DB_NAME)
                .createFromAsset(CatalogueInstaller.ASSET_DB)
                // The catalogue holds no user data: on a schema change, copy the new asset again.
                .fallbackToDestructiveMigration(dropAllTables = true)
                .build()
    }
}
