package gr.car_catalogue.data

import android.content.Context
import gr.car_catalogue.data.catalogue.CatalogueDatabase
import gr.car_catalogue.data.catalogue.CatalogueInstaller
import gr.car_catalogue.data.catalogue.CatalogueRepository
import gr.car_catalogue.data.settings.SettingsRepository
import gr.car_catalogue.data.user.UserDatabase
import gr.car_catalogue.data.user.UserRepository
import gr.car_catalogue.domain.tax.TaxService

/** Creates the app's long-lived objects once, on first use. */
class AppContainer(private val context: Context) {

    val catalogueInfo by lazy { CatalogueInstaller.readAssetInfo(context) }

    private val catalogueDb: CatalogueDatabase by lazy {
        CatalogueInstaller.prepare(context, catalogueInfo)
        CatalogueDatabase.open(context)
    }

    val catalogue by lazy { CatalogueRepository(catalogueDb) }

    val settings by lazy { SettingsRepository(context) }

    val tax by lazy { TaxService.load(context) }

    val user by lazy { UserRepository(UserDatabase.open(context)) }
}
