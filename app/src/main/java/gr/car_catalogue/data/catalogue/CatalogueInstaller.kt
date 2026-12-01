package gr.car_catalogue.data.catalogue

import android.content.Context
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * The catalogue ships as a prepopulated SQLite file in assets/database/, next to a small JSON file
 * that names its data version. When an app update brings a different data version, the installed
 * copy is deleted so Room copies the new one from the APK. User data lives in a separate database,
 * so refreshing the catalogue never touches favourites or lists.
 */
object CatalogueInstaller {

    const val DB_NAME = "catalogue.db"
    const val ASSET_DB = "database/catalogue.db"
    private const val ASSET_INFO = "database/catalogue.json"
    private const val PREFS = "catalogue_install"
    private const val KEY_VERSION = "data_version"

    @Serializable
    data class AssetInfo(
        val dataVersion: String,
        val schemaVersion: Int,
        val generatedAt: String = "",
        val variantCount: Int = 0,
    )

    private val json = Json { ignoreUnknownKeys = true }

    fun readAssetInfo(context: Context): AssetInfo =
        context.assets.open(ASSET_INFO).bufferedReader().use { json.decodeFromString(it.readText()) }

    /** Deletes the installed catalogue if it was copied from a different data version. */
    fun prepare(context: Context, info: AssetInfo) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (prefs.getString(KEY_VERSION, null) != info.dataVersion) {
            context.deleteDatabase(DB_NAME)
            prefs.edit().putString(KEY_VERSION, info.dataVersion).apply()
        }
    }
}
