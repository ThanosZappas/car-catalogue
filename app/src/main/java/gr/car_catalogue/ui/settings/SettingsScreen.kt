package gr.car_catalogue.ui.settings

import android.os.Build
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import android.text.format.Formatter
import coil3.SingletonImageLoader
import androidx.compose.material3.TextButton
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import gr.car_catalogue.BuildConfig
import gr.car_catalogue.R
import gr.car_catalogue.data.settings.AppPalette
import gr.car_catalogue.data.settings.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import gr.car_catalogue.data.settings.ThemeMode
import gr.car_catalogue.ui.LocalAppContainer
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(onBack: () -> Unit) {
    val container = LocalAppContainer.current
    val repo = container.settings
    val settings by repo.settings.collectAsStateWithLifecycle(Settings())
    val scope = rememberCoroutineScope()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.action_back))
                    }
                },
            )
        },
    ) { inner ->
        Column(Modifier.fillMaxSize().padding(inner).verticalScroll(rememberScrollState())) {
            SectionTitle(stringResource(R.string.settings_palette))
            Column(Modifier.selectableGroup()) {
                listOf(
                    Triple(AppPalette.SPORT, R.string.palette_sport, listOf(0xFF0C0D0F, 0xFF2B2E34, 0xFFFFC20E, 0xFFF4F2EC)),
                    Triple(AppPalette.GRAPE, R.string.palette_grape, listOf(0xFF170F11, 0xFF5C164E, 0xFF9B287B, 0xFFEDE4F5)),
                ).forEach { (palette, label, swatches) ->
                    ListItem(
                        headlineContent = { Text(stringResource(label)) },
                        leadingContent = { RadioButton(selected = settings.palette == palette, onClick = null) },
                        trailingContent = {
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                swatches.forEach { c ->
                                    Box(Modifier.size(18.dp).clip(CircleShape).background(Color(c)).border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape))
                                }
                            }
                        },
                        modifier = Modifier.selectable(
                            selected = settings.palette == palette,
                            role = Role.RadioButton,
                            onClick = { scope.launch { repo.setPalette(palette) } },
                        ),
                    )
                }
            }
            SectionTitle(stringResource(R.string.settings_theme))
            Column(Modifier.selectableGroup()) {
                listOf(
                    ThemeMode.SYSTEM to R.string.theme_system,
                    ThemeMode.LIGHT to R.string.theme_light,
                    ThemeMode.DARK to R.string.theme_dark,
                ).forEach { (mode, label) ->
                    ListItem(
                        headlineContent = { Text(stringResource(label)) },
                        leadingContent = { RadioButton(selected = settings.themeMode == mode, onClick = null) },
                        modifier = Modifier.selectable(
                            selected = settings.themeMode == mode,
                            role = Role.RadioButton,
                            onClick = { scope.launch { repo.setThemeMode(mode) } },
                        ),
                    )
                }
            }
            val dynamicSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
            ListItem(
                headlineContent = { Text(stringResource(R.string.settings_dynamic_color)) },
                supportingContent = { Text(stringResource(R.string.settings_dynamic_color_desc)) },
                trailingContent = { Switch(checked = settings.dynamicColor, onCheckedChange = null, enabled = dynamicSupported) },
                modifier = Modifier.toggleable(
                    value = settings.dynamicColor,
                    enabled = dynamicSupported,
                    role = Role.Switch,
                    onValueChange = { scope.launch { repo.setDynamicColor(it) } },
                ),
            )
            SectionTitle(stringResource(R.string.settings_photos))
            ListItem(
                headlineContent = { Text(stringResource(R.string.settings_photos_download)) },
                supportingContent = { Text(stringResource(R.string.settings_photos_download_desc)) },
                trailingContent = { Switch(checked = settings.photosEnabled, onCheckedChange = null) },
                modifier = Modifier.toggleable(
                    value = settings.photosEnabled,
                    role = Role.Switch,
                    onValueChange = { scope.launch { repo.setPhotosEnabled(it) } },
                ),
            )
            val context = LocalContext.current
            var cacheBytes by remember { mutableLongStateOf(SingletonImageLoader.get(context).diskCache?.size ?: 0L) }
            ListItem(
                headlineContent = { Text(stringResource(R.string.settings_photos_cache, Formatter.formatShortFileSize(context, cacheBytes))) },
                trailingContent = {
                    TextButton(onClick = {
                        val loader = SingletonImageLoader.get(context)
                        loader.memoryCache?.clear()
                        loader.diskCache?.clear()
                        cacheBytes = loader.diskCache?.size ?: 0L
                    }) { Text(stringResource(R.string.settings_photos_clear)) }
                },
            )
            SectionTitle(stringResource(R.string.settings_about))
            ListItem(headlineContent = { Text(stringResource(R.string.settings_app_version, BuildConfig.VERSION_NAME)) })
            ListItem(headlineContent = { Text(stringResource(R.string.settings_data_version, container.catalogueInfo.dataVersion)) })
            listOf(R.string.credits_data, R.string.credits_tax, R.string.credits_logos).forEach { res ->
                ListItem(supportingContent = { Text(stringResource(res)) }, headlineContent = {})
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 4.dp),
    )
}
