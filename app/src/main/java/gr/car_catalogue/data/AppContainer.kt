package gr.car_catalogue.data

import android.content.Context
import gr.car_catalogue.data.catalogue.CatalogueDatabase
import gr.car_catalogue.data.catalogue.CatalogueInstaller
import gr.car_catalogue.data.catalogue.CatalogueRepository
import gr.car_catalogue.data.settings.SettingsRepository

/** Creates the app's long-lived objects once, on first use. */
class AppContainer(private val context: Context) {

    val catalogueInfo by lazy { CatalogueInstaller.readAssetInfo(context) }

    private val catalogueDb: CatalogueDatabase by lazy {
        CatalogueInstaller.prepare(context, catalogueInfo)
        CatalogueDatabase.open(context)
    }

    val catalogue by lazy { CatalogueRepository(catalogueDb) }

    val settings by lazy { SettingsRepository(context) }
}
