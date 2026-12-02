package gr.car_catalogue.ui

import androidx.annotation.StringRes
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.CompareArrows
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import gr.car_catalogue.data.catalogue.SearchFilters
import gr.car_catalogue.ui.brands.BrandScreen
import gr.car_catalogue.ui.brands.ModelScreen
import gr.car_catalogue.ui.car.CarDetailScreen
import gr.car_catalogue.ui.search.SearchScreen
import gr.car_catalogue.ui.car.CarActions
import gr.car_catalogue.ui.lists.ListDetailScreen
import gr.car_catalogue.R
import gr.car_catalogue.data.AppContainer
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import gr.car_catalogue.ui.brands.BrandsScreen
import gr.car_catalogue.ui.components.LocalPhotosEnabled
import gr.car_catalogue.ui.compare.CompareScreen
import gr.car_catalogue.ui.explore.ExploreScreen
import gr.car_catalogue.ui.lists.ListsScreen
import gr.car_catalogue.ui.settings.SettingsScreen
import kotlinx.serialization.Serializable

val LocalAppContainer = staticCompositionLocalOf<AppContainer> { error("AppContainer not provided") }

@Serializable object ExploreRoute
@Serializable object BrandsRoute
@Serializable object ListsRoute
@Serializable object CompareRoute
@Serializable object SettingsRoute
@Serializable data class SearchRoute(val text: String = "", val brandId: String? = null, val openFilters: Boolean = false)
@Serializable data class BrandRoute(val brandId: String)
@Serializable data class ModelRoute(val modelId: String)
@Serializable data class CarRoute(val variantId: String)
@Serializable data class ListRoute(val listId: Long)

private enum class TopLevel(val route: Any, @StringRes val label: Int, val icon: ImageVector) {
    EXPLORE(ExploreRoute, R.string.nav_explore, Icons.Outlined.Search),
    BRANDS(BrandsRoute, R.string.nav_brands, Icons.Outlined.GridView),
    LISTS(ListsRoute, R.string.nav_lists, Icons.Outlined.FavoriteBorder),
    COMPARE(CompareRoute, R.string.nav_compare, Icons.AutoMirrored.Outlined.CompareArrows),
}

@Composable
fun AppRoot(container: AppContainer) {
    val settings by container.settings.settings.collectAsStateWithLifecycle(gr.car_catalogue.data.settings.Settings())
    CompositionLocalProvider(LocalAppContainer provides container, LocalPhotosEnabled provides settings.photosEnabled) {
        val nav = rememberNavController()
        val backStack by nav.currentBackStackEntryAsState()
        val destination = backStack?.destination
        val showBar = TopLevel.entries.any { tab -> destination?.hasRoute(tab.route::class) == true }

        Scaffold(
            // Screens draw under the status bar themselves (hero backgrounds); only the bottom inset is applied here.
            contentWindowInsets = WindowInsets(0),
            bottomBar = {
                if (showBar) {
                    NavigationBar {
                        TopLevel.entries.forEach { tab ->
                            val selected = destination?.hierarchy?.any { it.hasRoute(tab.route::class) } == true
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    nav.navigate(tab.route) {
                                        popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = { Icon(tab.icon, contentDescription = null) },
                                label = { Text(stringResource(tab.label)) },
                            )
                        }
                    }
                }
            },
        ) { inner ->
            Box(Modifier.fillMaxSize().padding(bottom = inner.calculateBottomPadding())) {
                NavHost(
                    navController = nav,
                    startDestination = ExploreRoute,
                    enterTransition = { fadeIn() },
                    exitTransition = { fadeOut() },
                ) {
                    composable<ExploreRoute> {
                        ExploreScreen(
                            onOpenSettings = { nav.navigate(SettingsRoute) },
                            onSearch = { openFilters -> nav.navigate(SearchRoute(openFilters = openFilters)) },
                            onOpenBrand = { nav.navigate(BrandRoute(it)) },
                            onOpenAllBrands = {
                                nav.navigate(BrandsRoute) {
                                    popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            onOpenModel = { nav.navigate(ModelRoute(it)) },
                        )
                    }
                    composable<BrandsRoute> { BrandsScreen(onOpenBrand = { nav.navigate(BrandRoute(it)) }) }
                    composable<SearchRoute> { entry ->
                        val r = entry.toRoute<SearchRoute>()
                        SearchScreen(
                            initialText = r.text,
                            initialFilters = SearchFilters(brandIds = setOfNotNull(r.brandId)),
                            openFilters = r.openFilters,
                            onBack = { nav.popBackStack() },
                            onOpenCar = { nav.navigate(CarRoute(it)) },
                        )
                    }
                    composable<BrandRoute> { entry ->
                        val r = entry.toRoute<BrandRoute>()
                        BrandScreen(
                            brandId = r.brandId,
                            onBack = { nav.popBackStack() },
                            onSearchBrand = { nav.navigate(SearchRoute(brandId = r.brandId)) },
                            onOpenModel = { nav.navigate(ModelRoute(it)) },
                        )
                    }
                    composable<ModelRoute> { entry ->
                        ModelScreen(
                            modelId = entry.toRoute<ModelRoute>().modelId,
                            onBack = { nav.popBackStack() },
                            onOpenCar = { nav.navigate(CarRoute(it)) },
                        )
                    }
                    composable<CarRoute> { entry ->
                        CarDetailScreen(
                            variantId = entry.toRoute<CarRoute>().variantId,
                            onBack = { nav.popBackStack() },
                            actions = { detail ->
                                CarActions(detail, onOpenCompare = {
                                    nav.navigate(CompareRoute) {
                                        popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                                        launchSingleTop = true
                                    }
                                })
                            },
                        )
                    }
                    composable<ListsRoute> { ListsScreen(onOpenList = { nav.navigate(ListRoute(it)) }) }
                    composable<ListRoute> { entry ->
                        ListDetailScreen(
                            listId = entry.toRoute<ListRoute>().listId,
                            onBack = { nav.popBackStack() },
                            onOpenCar = { nav.navigate(CarRoute(it)) },
                        )
                    }
                    composable<CompareRoute> {
                        CompareScreen(onOpenCar = { nav.navigate(CarRoute(it)) }, onSearch = { nav.navigate(SearchRoute()) })
                    }
                    composable<SettingsRoute> { SettingsScreen(onBack = { nav.popBackStack() }) }
                }
            }
        }
    }
}
