package gr.car_catalogue

import android.graphics.Bitmap
import android.util.Log
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import androidx.test.espresso.Espresso.closeSoftKeyboard
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import gr.car_catalogue.data.settings.AppPalette
import gr.car_catalogue.data.settings.ThemeMode
import gr.car_catalogue.data.user.SavedCar
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.io.FileOutputStream

/**
 * Screenshots for the README, taken on the real phone (tools/devicetest/readme_shots.sh), never an
 * emulator. Only the app's own window is captured (no status bar, notifications or other apps'
 * bubbles). Settings and compare slots changed here are put back at the end.
 */
@RunWith(AndroidJUnit4::class)
class ReadmeScreenshots {

    @get:Rule
    val rule = createEmptyComposeRule()

    private val app get() = ApplicationProvider.getApplicationContext<CarCatalogueApp>()
    private val outDir by lazy { File(app.getExternalFilesDir(null), "readme").apply { deleteRecursively(); mkdirs() } }

    @Test
    fun tour() {
        val settings = app.container.settings
        val user = app.container.user
        val settingsBefore = runBlocking { settings.settings.first() }
        val compareBefore = runBlocking { user.compareSlots().first().sortedBy { it.slot } }
        try {
            runBlocking {
                settings.setPalette(AppPalette.SPORT)
                settings.setThemeMode(ThemeMode.DARK)
                settings.setDynamicColor(false)
                settings.setPhotosEnabled(true)
                user.clearCompare(0); user.clearCompare(1)
                user.addToCompare(SavedCar(GR_YARIS, "Toyota GR Yaris 1.6 (2020–2024)"))
                user.addToCompare(SavedCar(IMPREZA, "Subaru Impreza 2.0 (2003–2006)"))
            }
            writeInsets()

            launch()
            settle(3_000)
            shot("01_explore")

            tab("Brands"); waitForText("Mercedes-Benz"); settle(1_500)
            shot("02_brands")

            rule.onNodeWithText("Toyota").performClick()
            waitForText("Aygo"); settle(3_000)
            shot("03_brand")

            rule.onNode(hasScrollAction()).performScrollToNode(hasText("GR Yaris"))
            rule.onAllNodesWithText("GR Yaris").onFirst().performClick()
            waitForText("GR Yaris 1.6")
            rule.onAllNodesWithText("GR Yaris 1.6").onFirst().performClick()
            waitForText("Road tax", substring = true)
            rule.waitUntil(15_000) {
                rule.onAllNodesWithContentDescription("Photo of a Toyota GR Yaris", substring = true)
                    .fetchSemanticsNodes().isNotEmpty()
            }
            settle(2_000)
            shot("04_car")
            rule.onNodeWithText("Engine code").performScrollTo()
            settle(800)
            shot("05_car_specs")

            launch()
            tab("Compare"); waitForText("Power"); settle(2_500)
            shot("06_compare")

            launch()
            rule.onNodeWithContentDescription("Model, engine, generation…").performClick()
            rule.onNode(hasSetTextAction()).performTextInput("mx-5")
            waitForText("MX-5 1.8", substring = true)
            closeSoftKeyboard(); waitForKeyboardGone(); settle(2_500)
            shot("07_search")

            launch()
            runBlocking { settings.setPalette(AppPalette.GRAPE) }
            settle(3_000)
            shot("08_explore_grape")
            rule.onNodeWithContentDescription("Settings").performClick()
            waitForText("Download car photos"); settle(800)
            shot("09_settings_grape")

            runBlocking { settings.setPalette(AppPalette.SPORT); settings.setThemeMode(ThemeMode.LIGHT) }
            launch()
            settle(3_000)
            shot("10_explore_light")
        } finally {
            runBlocking {
                settings.setPalette(settingsBefore.palette)
                settings.setThemeMode(settingsBefore.themeMode)
                settings.setDynamicColor(settingsBefore.dynamicColor)
                settings.setPhotosEnabled(settingsBefore.photosEnabled)
                user.clearCompare(0); user.clearCompare(1)
                compareBefore.forEach { user.addToCompare(SavedCar(it.variantId, it.label)) }
            }
        }
    }

    // --- helpers --------------------------------------------------------------------------------

    /** MIUI refuses activity starts from the app itself while it is in the background, but allows
     *  shell `am start`; each section starts the app afresh on Explore. */
    private fun launch() {
        repeat(2) { attempt ->
            shell("am start -W --activity-clear-task -n gr.car_catalogue/.MainActivity")
            val deadline = System.currentTimeMillis() + 12_000
            while (System.currentTimeMillis() < deadline) {
                val shown = runCatching {
                    rule.onAllNodesWithText("Every variant", substring = true).fetchSemanticsNodes().isNotEmpty()
                }.getOrDefault(false)
                if (shown) return
                Thread.sleep(250)
            }
            Log.w(TAG, "app not on screen after start attempt ${attempt + 1}")
        }
        error("Car Catalogue did not appear on screen")
    }

    private fun shell(cmd: String) {
        InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand(cmd).use { pfd ->
            java.io.FileInputStream(pfd.fileDescriptor).readBytes()
        }
    }

    /** Photos load asynchronously (Compose idling does not wait for them). */
    private fun settle(ms: Long) {
        rule.waitForIdle()
        Thread.sleep(ms)
        rule.waitForIdle()
    }

    /** Captures the app's own window only. */
    private fun shot(name: String) {
        val bmp = rule.onAllNodes(isRoot()).onFirst().captureToImage().asAndroidBitmap()
        FileOutputStream(File(outDir, "$name.png")).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        Log.i(TAG, "shot $name ${bmp.width}x${bmp.height}")
    }

    /** Status bar height in px, so the empty band behind it can be cropped off afterwards. */
    private fun writeInsets() {
        val res = app.resources
        val id = res.getIdentifier("status_bar_height", "dimen", "android")
        val top = if (id != 0) res.getDimensionPixelSize(id) else 0
        File(outDir, "insets.txt").writeText("status_bar_px=$top\ndensity=${res.displayMetrics.density}\n")
    }

    private fun waitForText(text: String, substring: Boolean = false, timeout: Long = 10_000) =
        rule.waitUntil(timeout) { rule.onAllNodesWithText(text, substring = substring).fetchSemanticsNodes().isNotEmpty() }

    private fun tab(label: String) =
        rule.onNode(hasText(label) and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)).performClick()

    private fun waitForKeyboardGone(timeoutMs: Long = 4_000) {
        val ui = InstrumentationRegistry.getInstrumentation().uiAutomation
        ui.serviceInfo = ui.serviceInfo.apply {
            flags = flags or android.accessibilityservice.AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS
        }
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            if (ui.windows.none { it.type == android.view.accessibility.AccessibilityWindowInfo.TYPE_INPUT_METHOD }) break
            Thread.sleep(100)
        }
        Thread.sleep(300)
        rule.waitForIdle()
    }

    private companion object {
        const val TAG = "ReadmeShots"
        const val GR_YARIS = "toyota/gr-yaris/1618cc-petrol-manual-192kw-awd-hatchback-2020-e651f8"
        const val IMPREZA = "subaru/impreza/1994cc-petrol-manual-165kw-awd-sedan-2003-4294fa"
    }
}
