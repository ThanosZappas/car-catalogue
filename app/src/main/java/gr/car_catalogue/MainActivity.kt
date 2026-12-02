package gr.car_catalogue

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import gr.car_catalogue.data.settings.Settings
import gr.car_catalogue.ui.AppRoot
import gr.car_catalogue.ui.theme.CarCatalogueTheme
import gr.car_catalogue.ui.theme.isDarkTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val container = (application as CarCatalogueApp).container

        setContent {
            val settings by container.settings.settings.collectAsStateWithLifecycle(Settings())
            val dark = isDarkTheme(settings.themeMode)

            // Status and navigation bar icons follow the app's theme, not only the system's.
            DisposableEffect(dark) {
                enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark },
                    navigationBarStyle = SystemBarStyle.auto(LightScrim, DarkScrim) { dark },
                )
                onDispose {}
            }

            CarCatalogueTheme(darkTheme = dark, palette = settings.palette, dynamicColor = settings.dynamicColor) {
                AppRoot(container)
            }
        }
    }

    private companion object {
        val LightScrim = Color.argb(0xe6, 0xFF, 0xFF, 0xFF)
        val DarkScrim = Color.argb(0x80, 0x1b, 0x1b, 0x1b)
    }
}
