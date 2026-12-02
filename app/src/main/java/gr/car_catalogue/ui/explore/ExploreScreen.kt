package gr.car_catalogue.ui.explore

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import gr.car_catalogue.R
import gr.car_catalogue.data.catalogue.BrandEntity
import gr.car_catalogue.data.catalogue.CatalogueRepository
import gr.car_catalogue.data.catalogue.ModelEntity
import gr.car_catalogue.ui.LocalAppContainer
import gr.car_catalogue.ui.brands.ModelCard
import gr.car_catalogue.ui.components.BrandMark
import gr.car_catalogue.ui.theme.LocalExtraColors
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

class ExploreViewModel(catalogue: CatalogueRepository) : ViewModel() {
    val brands: StateFlow<List<BrandEntity>> = catalogue.brands()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val popular: StateFlow<List<ModelEntity>> = catalogue.popularModels(12)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
}

@Composable
fun ExploreScreen(
    onOpenSettings: () -> Unit,
    onSearch: (openFilters: Boolean) -> Unit,
    onOpenBrand: (String) -> Unit,
    onOpenAllBrands: () -> Unit,
    onOpenModel: (String) -> Unit,
) {
    val container = LocalAppContainer.current
    val vm: ExploreViewModel = viewModel { ExploreViewModel(container.catalogue) }
    val brands by vm.brands.collectAsStateWithLifecycle()
    val popular by vm.popular.collectAsStateWithLifecycle()

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Hero(onOpenSettings, onSearch)
        SectionHeader(stringResource(R.string.section_brands), action = stringResource(R.string.see_all), onAction = onOpenAllBrands)
        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            items(brands, key = { it.id }) { brand ->
                Column(
                    Modifier
                        .width(68.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(role = Role.Button) { onOpenBrand(brand.id) }
                        .padding(vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    BrandMark(brand.name, size = 52.dp, logoAsset = brand.logoAsset)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        brand.name,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        if (popular.isNotEmpty()) {
            SectionHeader(stringResource(R.string.popular_models))
            LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                items(popular, key = { it.id }) { m ->
                    ModelCard(m, onClick = { onOpenModel(m.id) }, modifier = Modifier.width(176.dp), brandName = brands.firstOrNull { it.id == m.brandId }?.name)
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun SectionHeader(title: String, action: String? = null, onAction: () -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 16.dp).heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        if (action != null) TextButton(onClick = onAction) { Text(action) }
    }
}

@Composable
private fun Hero(onOpenSettings: () -> Unit, onSearch: (Boolean) -> Unit) {
    val cs = MaterialTheme.colorScheme
    Box(
        Modifier
            .fillMaxWidth()
            .background(Brush.radialGradient(listOf(LocalExtraColors.current.glow, cs.background), center = Offset(900f, 0f), radius = 1100f))
            .statusBarsPadding()
            .padding(start = 20.dp, end = 8.dp, bottom = 20.dp),
    ) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.app_name),
                    style = MaterialTheme.typography.labelLarge,
                    color = cs.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = onOpenSettings) {
                    Icon(Icons.Outlined.Settings, contentDescription = stringResource(R.string.action_settings))
                }
            }
            Text(
                stringResource(R.string.home_headline),
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.padding(top = 4.dp, bottom = 16.dp, end = 12.dp),
            )
            SearchPill(onSearch, Modifier.padding(end = 12.dp))
        }
    }
}

@Composable
private fun SearchPill(onSearch: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    val hint = stringResource(R.string.search_hint)
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(CircleShape)
            .background(cs.surfaceContainerHigh)
            .clickable(role = Role.Button) { onSearch(false) }
            .semantics { contentDescription = hint }
            .padding(start = 18.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Outlined.Search, null, tint = cs.onSurfaceVariant)
        Text(hint, color = cs.onSurfaceVariant, modifier = Modifier.weight(1f).padding(horizontal = 12.dp), maxLines = 1)
        IconButton(
            onClick = { onSearch(true) },
            modifier = Modifier.size(44.dp).clip(CircleShape).background(LocalExtraColors.current.cta),
        ) {
            Icon(Icons.Outlined.Tune, contentDescription = stringResource(R.string.action_filters), tint = LocalExtraColors.current.onCta)
        }
    }
}
