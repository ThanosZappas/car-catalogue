package gr.car_catalogue

import android.app.Activity
import android.app.Instrumentation
import android.content.Intent
import android.graphics.Bitmap
import android.util.Log
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import androidx.test.espresso.Espresso.closeSoftKeyboard
import androidx.test.espresso.Espresso.pressBack
import androidx.test.espresso.intent.Intents
import androidx.test.espresso.intent.Intents.intended
import androidx.test.espresso.intent.Intents.intending
import androidx.test.espresso.intent.matcher.IntentMatchers.hasAction
import androidx.test.espresso.intent.matcher.IntentMatchers.hasData
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import gr.car_catalogue.data.settings.ThemeMode
import gr.car_catalogue.data.user.SavedCar
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.io.FileOutputStream

/**
 * Milestone device tests. Run on the real phone over adb (tools/devicetest/run.sh), never an
 * emulator. Screenshots go to the app's external files dir and are pulled by the script; they are
 * taken only while this app is in front.
 */
@RunWith(AndroidJUnit4::class)
class DeviceTest {

    /** MIUI refuses activity starts from the app itself while it is in the background, but allows
     *  shell `am start`; so each test starts the app through the shell and then drives it. */
    @get:Rule
    val rule = createEmptyComposeRule()

    private val app get() = ApplicationProvider.getApplicationContext<CarCatalogueApp>()

    @Before
    fun resetAndLaunch() {
        runBlocking {
            app.container.user.clearCompare(0)
            app.container.user.clearCompare(1)
            app.container.settings.setThemeMode(ThemeMode.SYSTEM)
            app.container.settings.setPalette(gr.car_catalogue.data.settings.AppPalette.SPORT)
        }
        // Start through the shell, then wait for the first frame; start once more if it did not appear.
        repeat(2) { attempt ->
            shell("am start -W --activity-clear-task -n gr.car_catalogue/.MainActivity")
            val deadline = System.currentTimeMillis() + 12_000
            while (System.currentTimeMillis() < deadline) {
                val shown = runCatching {
                    rule.onAllNodesWithText("Every variant", substring = true).fetchSemanticsNodes().isNotEmpty()
                }.getOrDefault(false) // no Compose hierarchy yet
                if (shown) return
                Thread.sleep(250)
            }
            Log.w("DeviceTest", "app not on screen after start attempt ${attempt + 1}")
        }
        error("Car Catalogue did not appear on screen")
    }

    private fun shell(cmd: String) {
        InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand(cmd).use { pfd ->
            java.io.FileInputStream(pfd.fileDescriptor).readBytes()
        }
    }

    // --- helpers --------------------------------------------------------------------------------

    private fun shot(name: String) {
        rule.waitForIdle()
        val bmp = InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot() ?: return
        val dir = File(app.getExternalFilesDir(null), "devicetest").apply { mkdirs() }
        FileOutputStream(File(dir, "$name.png")).use { bmp.compress(Bitmap.CompressFormat.PNG, 85, it) }
    }

    private fun waitForText(text: String, substring: Boolean = false, timeout: Long = 8_000) =
        rule.waitUntil(timeout) { rule.onAllNodesWithText(text, substring = substring).fetchSemanticsNodes().isNotEmpty() }

    private fun tab(label: String) =
        rule.onNode(hasText(label) and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)).performClick()

    private fun openSearch(query: String) {
        rule.onNodeWithContentDescription("Model, engine, generation…").performClick()
        rule.onNode(hasSetTextAction()).performTextInput(query)
    }

    private fun openFirstCar(query: String, expect: String) {
        openSearch(query)
        waitForText(expect)
        rule.onAllNodesWithText(expect).onFirst().performClick()
        waitForText("Road tax", substring = true)
        // The keyboard from the search field is still sliding away; taps on the bottom bar would hit it.
        closeSoftKeyboard()
        waitForKeyboardGone()
    }

    /** Waits until no input-method window is on screen (its exit animation outlives closeSoftKeyboard). */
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

    // --- M1 -------------------------------------------------------------------------------------

    @Test
    fun m1_launchShowsBrandsFromBundledDatabase() {
        waitForText("Every variant", substring = true)
        waitForText("Daihatsu")
        shot("m1_01_explore")
    }

    @Test
    fun m1_tabsNavigate() {
        tab("Brands"); waitForText("Mercedes-Benz"); shot("m1_02_brands")
        tab("Lists"); waitForText("Favourites"); shot("m1_03_lists")
        tab("Compare"); waitForText("Pick two cars"); shot("m1_04_compare")
        tab("Explore"); waitForText("Every variant", substring = true)
    }

    @Test
    fun m1_themeSettingsApplyAndPersist() = runBlocking {
        rule.onNodeWithContentDescription("Settings").performClick()
        waitForText("Dark")
        rule.onNodeWithText("Dark").performClick()
        rule.waitUntil(5_000) { runBlocking { app.container.settings.settings.first().themeMode == ThemeMode.DARK } }
        shot("m1_05_settings_dark")
        rule.onNodeWithText("Light").performClick()
        rule.waitUntil(5_000) { runBlocking { app.container.settings.settings.first().themeMode == ThemeMode.LIGHT } }
        shot("m1_06_settings_light")
        rule.onNodeWithText("Grape: grape and lilac").performClick()
        rule.waitUntil(5_000) { runBlocking { app.container.settings.settings.first().palette == gr.car_catalogue.data.settings.AppPalette.GRAPE } }
        shot("m1_07_settings_grape")
        waitForText("Catalogue data: 2026", substring = true)
    }

    // --- M5 -------------------------------------------------------------------------------------

    @Test
    fun m5_searchIsFastAndFindsTheCar() {
        val start = System.nanoTime()
        openSearch("corolla hybrid")
        waitForText("Corolla 1.8 Hybrid")
        val ms = (System.nanoTime() - start) / 1_000_000
        Log.i("DeviceTest", "search latency incl. typing and 180 ms debounce: $ms ms")
        assertTrue("search took $ms ms", ms < 3_000)
        shot("m5_01_search_results")
    }

    @Test
    fun m5_emptyStateForNoMatches() {
        openSearch("zzqqxxnotacar")
        waitForText("No cars match")
        shot("m5_02_empty")
    }

    @Test
    fun m5_filtersNarrowResults() {
        openSearch("yaris")
        waitForText("variants", substring = true)
        rule.onNodeWithContentDescription("Filters").performClick()
        waitForText("Diesel")
        rule.onNodeWithText("Diesel").performScrollTo().performClick()
        shot("m5_03_filter_sheet")
        rule.onAllNodesWithText("Show ", substring = true).onFirst().performClick()
        waitForText("Diesel")
        waitForText("Yaris 1.4 Diesel")
        shot("m5_04_filtered")
    }

    @Test
    fun m5_carPageShowsSpecsAndTax() {
        openFirstCar("corolla 1.8 hybrid", "Corolla 1.8 Hybrid")
        waitForText("per year", substring = true)
        rule.onNodeWithText("Engine code").performScrollTo()
        shot("m5_05_car_detail")
        rule.onNodeWithContentDescription("Previous year").performClick()
        waitForText("per year", substring = true)
        shot("m5_06_car_detail_prev_year")
    }

    @Test
    fun m5_cc_taxedCarShowsBand() {
        openFirstCar("starlet 1.3", "Starlet 1.3")
        waitForText("By engine size", substring = true)
        shot("m5_07_cc_tax")
    }

    @Test
    fun m5_brandToModelToCar() {
        tab("Brands")
        waitForText("Toyota")
        rule.onNodeWithText("Toyota").performClick()
        waitForText("Aygo")
        rule.onNode(hasScrollAction()).performScrollToNode(hasText("Corolla"))
        waitForText("Corolla")
        shot("m5_08_brand")
        rule.onAllNodesWithText("Corolla").onFirst().performClick()
        waitForText("Corolla 1.8 Hybrid")
        shot("m5_09_model")
        rule.onAllNodesWithText("Corolla 1.8 Hybrid").onFirst().performClick()
        waitForText("Road tax", substring = true)
    }

    // --- M6 -------------------------------------------------------------------------------------

    /** Opens a car through Brands -> brand -> model, without the search keyboard. */
    private fun openCarViaBrand(brand: String, model: String, variant: String) {
        tab("Brands")
        waitForText(brand)
        rule.onNodeWithText(brand).performClick()
        waitForText(brand)
        rule.onNode(hasScrollAction()).performScrollToNode(hasText(model))
        rule.onAllNodesWithText(model).onFirst().performClick()
        waitForText(variant)
        rule.onAllNodesWithText(variant).onFirst().performClick()
        waitForText("Road tax", substring = true)
        rule.waitForIdle()
    }

    @Test
    fun m6_favouriteAndListFromCarPage() {
        openCarViaBrand("Toyota", "Prius", "Prius 1.8 Hybrid")
        rule.onNodeWithContentDescription("Save to favourites").performClick()
        rule.onNodeWithContentDescription("Add to list").performClick()
        waitForText("List name")
        rule.onNode(hasSetTextAction()).performTextInput("Device test list")
        rule.onNode(hasSetTextAction()).performImeAction()   // keyboard "Done" creates the list
        waitForText("Device test list")
        shot("m6_01_add_to_list")
        closeSoftKeyboard()
        pressBack()                       // close the sheet
        waitForKeyboardGone()
        pressBack(); pressBack(); pressBack()   // car -> model -> brand -> Brands tab
        tab("Lists")
        waitForText("Device test list")
        shot("m6_02_lists")
        rule.onNodeWithText("Favourites").performClick()
        waitForText("Prius 1.8 Hybrid", substring = true)
        shot("m6_03_favourites")
    }

    @Test
    fun m6_compareTwoCars() = runBlocking {
        val user = app.container.user
        val a = app.container.catalogue.detail(findId("corolla 1.8 hybrid"))!!
        val b = app.container.catalogue.detail(findId("civic"))!!
        user.addToCompare(SavedCar(a.variant.id, a.variant.name))
        user.addToCompare(SavedCar(b.variant.id, b.variant.name))
        tab("Compare")
        waitForText("Power")
        shot("m6_04_compare")
    }

    @Test
    fun m6_exportImportRoundTrip() = runBlocking {
        val user = app.container.user
        Log.i("DeviceTest", "rt: create")
        val id = user.createList("Round trip")
        Log.i("DeviceTest", "rt: add")
        user.addToList(id, SavedCar("toyota/x/test", "Toyota Test (2020)"))
        Log.i("DeviceTest", "rt: export")
        val json = user.exportJson()
        Log.i("DeviceTest", "rt: delete")
        user.deleteList(id)
        Log.i("DeviceTest", "rt: import")
        val result = user.importJson(json)
        Log.i("DeviceTest", "rt: check")
        assertTrue(result.listsCreated >= 1)
        val back = user.lists().first().first { it.name == "Round trip" }
        assertEquals(1, back.itemCount)
        user.deleteList(back.id)
    }

    // --- M9 -------------------------------------------------------------------------------------

    @Test
    fun m9_carPageShowsPhotoAndCredit() {
        openFirstCar("corolla 1.8 hybrid", "Corolla 1.8 Hybrid")
        // The photo comes from the CDN; give the first download a moment.
        rule.waitUntil(15_000) {
            rule.onAllNodesWithContentDescription("Photo of a Toyota Corolla", substring = true).fetchSemanticsNodes().isNotEmpty()
        }
        Thread.sleep(1_500)
        shot("m9_01_car_photo")
        rule.onNodeWithText("Photo:", substring = true).performScrollTo()
        shot("m9_02_photo_credit")
    }

    @Test
    fun m9_photoSettings() {
        tab("Brands"); waitForText("Toyota"); Thread.sleep(1_500); shot("m9_03_brands")
        tab("Explore")
        rule.onNodeWithContentDescription("Settings").performClick()
        waitForText("Download car photos")
        rule.onNodeWithText("Photo cache", substring = true).performScrollTo()
        shot("m9_04_photo_settings")
        rule.onNodeWithText("Clear").performClick()
    }

    // --- M7 -------------------------------------------------------------------------------------

    @Test
    fun m7_findUsedOpensCarGrModelSearch() {
        Intents.init()
        try {
            intending(hasAction(Intent.ACTION_VIEW)).respondWith(Instrumentation.ActivityResult(Activity.RESULT_OK, null))
            openFirstCar("corolla 1.8 hybrid", "Corolla 1.8 Hybrid")
            rule.onNodeWithText("Find used").performClick()
            intended(hasData("https://www.car.gr/used-cars/toyota/corolla.html"))
        } finally {
            Intents.release()
        }
    }

    private suspend fun findId(query: String): String =
        app.container.catalogue.firstMatch(query)?.id ?: error("no catalogue match for '$query'")
}
