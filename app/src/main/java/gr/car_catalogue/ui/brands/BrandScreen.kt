package gr.car_catalogue.ui.brands

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import gr.car_catalogue.R
import gr.car_catalogue.data.catalogue.BrandEntity
import gr.car_catalogue.data.catalogue.ModelEntity
import gr.car_catalogue.data.catalogue.VariantRow
import gr.car_catalogue.ui.LocalAppContainer
import gr.car_catalogue.ui.components.BrandMark
import gr.car_catalogue.ui.theme.LocalExtraColors
import gr.car_catalogue.ui.components.CarPhoto
import gr.car_catalogue.ui.components.Fmt
import gr.car_catalogue.ui.components.VariantCard
import gr.car_catalogue.ui.components.yearsText

@Composable
fun BrandScreen(brandId: String, onBack: () -> Unit, onSearchBrand: () -> Unit, onOpenModel: (String) -> Unit) {
    val container = LocalAppContainer.current
    val brand by produceState<BrandEntity?>(null, brandId) { value = container.catalogue.brand(brandId) }
    val models by remember(brandId) { container.catalogue.models(brandId) }.collectAsStateWithLifecycle(emptyList())
    val cs = MaterialTheme.colorScheme

    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 156.dp),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .background(Brush.radialGradient(listOf(LocalExtraColors.current.glow, cs.background), radius = 900f))
                    .statusBarsPadding(),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.action_back)) }
                    Spacer(Modifier.weight(1f))
                    IconButton(onClick = onSearchBrand) { Icon(Icons.Outlined.Search, stringResource(R.string.search_title)) }
                }
                Row(Modifier.padding(horizontal = 4.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    BrandMark(brand?.name ?: "", size = 56.dp, logoAsset = brand?.logoAsset)
                    Spacer(Modifier.size(14.dp))
                    Column {
                        Text(brand?.name ?: "", style = MaterialTheme.typography.headlineMedium)
                        Text(
                            pluralStringResource(R.plurals.models, models.size, models.size),
                            style = MaterialTheme.typography.bodyMedium,
                            color = cs.onSurfaceVariant,
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
        }
        items(models, key = { it.id }) { m -> ModelCard(m, onClick = { onOpenModel(m.id) }) }
    }
}

@Composable
fun ModelCard(m: ModelEntity, onClick: () -> Unit, modifier: Modifier = Modifier, brandName: String? = null) {
    val cs = MaterialTheme.colorScheme
    Surface(
        color = cs.surfaceContainer,
        shape = RoundedCornerShape(18.dp),
        modifier = modifier.clip(RoundedCornerShape(18.dp)).clickable(role = Role.Button, onClick = onClick),
    ) {
        Column {
            CarPhoto(m.imagePath, Modifier.fillMaxWidth().aspectRatio(16f / 9f), iconSize = 40.dp)
            Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                if (brandName != null) {
                    Text(brandName.uppercase(), style = MaterialTheme.typography.labelSmall, color = cs.primary, maxLines = 1)
                }
                Text(m.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    "${yearsText(m.yearFrom, m.yearTo)} · ${pluralStringResource(R.plurals.variants, m.variantCount, Fmt.int(m.variantCount))}",
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
fun ModelScreen(modelId: String, onBack: () -> Unit, onOpenCar: (String) -> Unit) {
    val container = LocalAppContainer.current
    val model by produceState<ModelEntity?>(null, modelId) { value = container.catalogue.model(modelId) }
    val brand by produceState<BrandEntity?>(null, model) { value = model?.let { container.catalogue.brand(it.brandId) } }
    val variants by remember(modelId) { container.catalogue.variantsOfModel(modelId) }
        .collectAsStateWithLifecycle(emptyList<VariantRow>())

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        item {
            Column(Modifier.statusBarsPadding()) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.action_back)) }
                Text(
                    (brand?.name ?: "").uppercase(),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(start = 4.dp),
                )
                Text(model?.name ?: "", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(start = 4.dp))
                model?.let {
                    Text(
                        "${yearsText(it.yearFrom, it.yearTo)} · ${pluralStringResource(R.plurals.variants, it.variantCount, Fmt.int(it.variantCount))}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
                    )
                }
            }
        }
        items(variants, key = { it.id }) { v -> VariantCard(v, onClick = { onOpenCar(v.id) }, showBrand = false) }
    }
}
