package gr.car_catalogue

import android.app.Application
import gr.car_catalogue.data.AppContainer

class CarCatalogueApp : Application() {

    /** Manual dependency container: the app is small enough that a DI framework would only add weight. */
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
