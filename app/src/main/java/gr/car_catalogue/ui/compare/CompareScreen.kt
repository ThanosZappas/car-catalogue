package gr.car_catalogue.ui.compare

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.CompareArrows
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import gr.car_catalogue.R
import gr.car_catalogue.data.catalogue.VariantEntity
import gr.car_catalogue.data.user.CompareSlotEntity
import gr.car_catalogue.domain.compare.CompareRow
import gr.car_catalogue.domain.compare.Row
import gr.car_catalogue.domain.compare.rankedRows
import gr.car_catalogue.ui.LocalAppContainer
import gr.car_catalogue.ui.components.CarPhoto
import gr.car_catalogue.ui.components.EmptyState
import gr.car_catalogue.ui.components.Fmt
import gr.car_catalogue.ui.components.bodyLabel
import gr.car_catalogue.ui.components.drivetrainLabel
import gr.car_catalogue.ui.components.fuelLabel
import gr.car_catalogue.ui.components.transmissionLabel
import gr.car_catalogue.ui.components.yearsText
import kotlinx.coroutines.launch

private data class Slot(val entity: CompareSlotEntity, val variant: VariantEntity?, val brand: String?, val imagePath: String?)

@Composable
fun CompareScreen(onOpenCar: (String) -> Unit, onSearch: () -> Unit) {
    val container = LocalAppContainer.current
    val slotsRaw by remember { container.user.compareSlots() }.collectAsStateWithLifecycle(null)
    val slots by produceState<List<Slot>?>(null, slotsRaw) {
        val raw = slotsRaw ?: return@produceState
        val variants = container.catalogue.variants(raw.map { it.variantId }).associateBy { it.id }
        val rows = container.catalogue.rows(raw.map { it.variantId })
        value = raw.map { Slot(it, variants[it.variantId], rows[it.variantId]?.brandName, rows[it.variantId]?.imagePath) }
    }
    val scope = rememberCoroutineScope()
    val current = slots ?: return Box(Modifier.fillMaxSize())

    Column(Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState())) {
        Text(
            stringResource(R.string.nav_compare),
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
        )
        if (current.isEmpty()) {
            EmptyState(
                Icons.AutoMirrored.Outlined.CompareArrows,
                stringResource(R.string.compare_empty_title),
                stringResource(R.string.compare_empty_body),
                modifier = Modifier.height(420.dp),
            )
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Button(onClick = onSearch) {
                    Icon(Icons.Outlined.Search, null, Modifier.padding(end = 8.dp))
                    Text(stringResource(R.string.search_title))
                }
            }
            return@Column
        }
        Row(Modifier.padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (i in 0..1) {
                val s = current.firstOrNull { it.entity.slot == i }
                Box(Modifier.weight(1f)) {
                    if (s == null) EmptySlot(onSearch) else SlotCard(s, onOpen = { onOpenCar(s.entity.variantId) }) {
                        scope.launch { container.user.clearCompare(i) }
                    }
                }
            }
        }
        val a = current.firstOrNull { it.entity.slot == 0 }?.variant
        val b = current.firstOrNull { it.entity.slot == 1 }?.variant
        if (a != null && b != null) {
            CompareTable(a, b)
        } else {
            Text(
                stringResource(R.string.compare_need_two),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(20.dp),
            )
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun SlotCard(s: Slot, onOpen: () -> Unit, onRemove: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Surface(color = cs.surfaceContainer, shape = RoundedCornerShape(18.dp), modifier = Modifier.clip(RoundedCornerShape(18.dp)).clickable(role = Role.Button, onClick = onOpen)) {
        Column {
            Box {
                CarPhoto(s.imagePath, Modifier.fillMaxWidth().aspectRatio(16f / 10f), iconSize = 40.dp)
                IconButton(onClick = onRemove, modifier = Modifier.align(Alignment.TopEnd)) {
                    Icon(Icons.Outlined.Close, stringResource(R.string.compare_remove, s.entity.label))
                }
            }
            Column(Modifier.padding(10.dp)) {
                s.brand?.let { Text(it.uppercase(), style = MaterialTheme.typography.labelSmall, color = cs.primary, fontWeight = FontWeight.Bold) }
                Text(s.variant?.name ?: s.entity.label, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                s.variant?.let { Text(yearsText(it.yearFrom, it.yearTo), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant) }
                    ?: Text(stringResource(R.string.car_missing_from_catalogue), style = MaterialTheme.typography.bodySmall, color = cs.error)
            }
        }
    }
}

@Composable
private fun EmptySlot(onSearch: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Surface(color = cs.surfaceContainerLow, shape = RoundedCornerShape(18.dp), modifier = Modifier.clip(RoundedCornerShape(18.dp)).clickable(role = Role.Button, onClick = onSearch)) {
        Column(Modifier.fillMaxWidth().aspectRatio(0.9f).padding(12.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(Icons.Outlined.Search, null, tint = cs.onSurfaceVariant)
            Spacer(Modifier.height(8.dp))
            Text(stringResource(R.string.compare_pick_second), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
        }
    }
}

@Composable
private fun CompareTable(a: VariantEntity, b: VariantEntity) {
    val tax = LocalAppContainer.current.tax
    val ranked = remember(a.id, b.id) { rankedRows(a, b, tax) }.associateBy { it.row }
    val cs = MaterialTheme.colorScheme
    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FactRow(stringResource(R.string.spec_years), yearsText(a.yearFrom, a.yearTo), yearsText(b.yearFrom, b.yearTo))
        FactRow(stringResource(R.string.detail_engine), cc(a), cc(b))
        FactRow(stringResource(R.string.spec_fuel), fuelLabel(a.fuel) ?: "—", fuelLabel(b.fuel) ?: "—")
        BarRow(stringResource(R.string.spec_power), ranked.getValue(Row.POWER)) { "${it.toInt()} ${stringResource(R.string.unit_hp)}" }
        FactRow(stringResource(R.string.spec_gearbox), gear(a), gear(b))
        FactRow(stringResource(R.string.spec_drive), drivetrainLabel(a.drivetrain) ?: "—", drivetrainLabel(b.drivetrain) ?: "—")
        FactRow(stringResource(R.string.spec_body), bodyLabel(a.bodyType) ?: "—", bodyLabel(b.bodyType) ?: "—")
        val co2 = ranked.getValue(Row.CO2)
        BarRow(stringResource(R.string.detail_co2) + (co2.unitNote?.let { " ($it)" } ?: ""), co2) { "${it.toInt()} ${stringResource(R.string.unit_gkm)}" }
        val cons = ranked.getValue(Row.CONSUMPTION)
        BarRow(stringResource(R.string.compare_consumption) + (cons.unitNote?.let { " ($it)" } ?: ""), cons) { "${Fmt.decimal(it)} ${stringResource(R.string.unit_l100)}" }
        BarRow(stringResource(R.string.spec_weight), ranked.getValue(Row.WEIGHT)) { "${Fmt.int(it.toInt())} ${stringResource(R.string.unit_kg)}" }
        BarRow(stringResource(R.string.compare_tax), ranked.getValue(Row.TAX)) { Fmt.euros(it.toLong()) }
        Text(stringResource(R.string.compare_legend), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
    }
}

@Composable
private fun cc(v: VariantEntity): String = if (v.engineCc > 0) "${Fmt.int(v.engineCc)} ${stringResource(R.string.unit_cc)}" else "—"

@Composable
private fun gear(v: VariantEntity): String = listOfNotNull(transmissionLabel(v.transmission), v.gearbox).distinct().joinToString(" · ")

@Composable
private fun FactRow(label: String, a: String, b: String) {
    val cs = MaterialTheme.colorScheme
    Surface(color = cs.surfaceContainer, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp).semantics(mergeDescendants = true) {}) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant)
            Row {
                Text(a, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                Text(b, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            }
        }
    }
}

/** Paired bars: each bar's length is its share of the larger value; the better one is highlighted. */
@Composable
private fun BarRow(label: String, r: CompareRow, format: @Composable (Double) -> String) {
    val cs = MaterialTheme.colorScheme
    val unknown = stringResource(R.string.spec_unknown)
    val aText = r.a?.let { format(it) } ?: unknown
    val bText = r.b?.let { format(it) } ?: unknown
    val better = stringResource(R.string.compare_better)
    val cd = buildString {
        append("$label: $aText, $bText")
        r.winner?.let { append(". $better: ${if (it == 0) aText else bText}") }
    }
    val max = maxOf(r.a ?: 0.0, r.b ?: 0.0).takeIf { it > 0 } ?: 1.0
    Surface(color = cs.surfaceContainer, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) { contentDescription = cd }) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant)
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf(r.a to aText, r.b to bText).forEachIndexed { i, (v, text) ->
                    val win = r.winner == i
                    Column(Modifier.weight(1f)) {
                        Box(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)).background(cs.surfaceContainerHighest)) {
                            if (v != null) {
                                Box(
                                    Modifier.fillMaxWidth((v / max).toFloat().coerceIn(0.03f, 1f)).fillMaxHeight()
                                        .clip(RoundedCornerShape(4.dp)).background(if (win) cs.primary else cs.outline),
                                )
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
                            Text(
                                text,
                                style = MaterialTheme.typography.titleSmall,
                                color = if (win) cs.primary else cs.onSurface,
                                fontWeight = if (win) FontWeight.Bold else FontWeight.Normal,
                            )
                            if (win) Icon(Icons.Outlined.Check, null, tint = cs.primary, modifier = Modifier.padding(start = 4.dp).size(16.dp))
                        }
                    }
                }
            }
        }
    }
}
