package gr.car_catalogue.ui.car

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import gr.car_catalogue.R
import gr.car_catalogue.data.catalogue.CarDetail
import gr.car_catalogue.data.catalogue.Fuel
import gr.car_catalogue.data.catalogue.VariantEntity
import gr.car_catalogue.data.catalogue.enumOrNull
import gr.car_catalogue.domain.tax.Cycle
import gr.car_catalogue.domain.tax.TaxEstimate
import gr.car_catalogue.domain.tax.TaxFlag
import gr.car_catalogue.domain.tax.TaxResult
import gr.car_catalogue.domain.tax.TaxService
import gr.car_catalogue.domain.tax.UnavailableReason
import gr.car_catalogue.ui.LocalAppContainer
import gr.car_catalogue.ui.components.CarPhoto
import gr.car_catalogue.ui.components.photoUrl
import gr.car_catalogue.ui.components.EmptyState
import gr.car_catalogue.ui.components.Fmt
import gr.car_catalogue.ui.components.SpecChip
import gr.car_catalogue.ui.components.bodyLabel
import gr.car_catalogue.ui.components.drivetrainLabel
import gr.car_catalogue.ui.components.fuelLabel
import gr.car_catalogue.ui.components.transmissionLabel
import gr.car_catalogue.ui.components.yearsText
import org.json.JSONObject

@Composable
fun CarDetailScreen(
    variantId: String,
    onBack: () -> Unit,
    actions: @Composable (CarDetail) -> Unit = {},
) {
    val container = LocalAppContainer.current
    val state by produceState<Result<CarDetail?>?>(null, variantId) {
        value = runCatching { container.catalogue.detail(variantId) }
    }
    val detail = state?.getOrNull()
    when {
        state == null -> Box(Modifier.fillMaxSize())
        detail == null -> Column(Modifier.fillMaxSize().statusBarsPadding()) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.action_back)) }
            EmptyState(Icons.Outlined.DirectionsCar, stringResource(R.string.not_found_title), stringResource(R.string.not_found_body))
        }
        else -> Detail(detail, container.tax, onBack, actions)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Detail(d: CarDetail, tax: TaxService, onBack: () -> Unit, actions: @Composable (CarDetail) -> Unit) {
    val v = d.variant
    val cs = MaterialTheme.colorScheme
    var year by rememberSaveable(v.id) { mutableIntStateOf(tax.defaultYear(v)) }
    val estimate = tax.estimate(v, year)
    val prov = remember(v.provenance) { parseProvenance(v.provenance) }

    val scroll = rememberScrollState()
    Column(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f)) {
        Column(Modifier.fillMaxSize().verticalScroll(scroll)) {
            // Hero
            Box(Modifier.fillMaxWidth().heightIn(min = 230.dp)) {
                CarPhoto(
                    d.image?.path,
                    Modifier.matchParentSize(),
                    iconSize = 96.dp,
                    contentDescription = stringResource(R.string.photo_cd, d.brand.name, d.model.name),
                )
                Box(
                    Modifier.matchParentSize().background(
                        Brush.verticalGradient(0.45f to androidx.compose.ui.graphics.Color.Transparent, 1f to cs.background),
                    ),
                )
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.statusBarsPadding().padding(4.dp).clip(CircleShape).background(cs.surface.copy(alpha = 0.6f)),
                ) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.action_back)) }
                Column(Modifier.align(Alignment.BottomStart).padding(horizontal = 20.dp, vertical = 12.dp)) {
                    Text(d.brand.name.uppercase(), style = MaterialTheme.typography.labelLarge, color = cs.primary, fontWeight = FontWeight.Bold)
                    Text(v.name, style = MaterialTheme.typography.headlineMedium, modifier = Modifier.semantics { heading() })
                }
            }
            FlowRow(
                Modifier.padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                SpecChip(yearsText(v.yearFrom, v.yearTo), emphasised = true)
                bodyLabel(v.bodyType)?.let { SpecChip(it) }
                fuelLabel(v.fuel)?.let { SpecChip(it) }
                transmissionLabel(v.transmission)?.let { SpecChip(it) }
                drivetrainLabel(v.drivetrain)?.let { SpecChip(it) }
            }
            Tiles(v, estimate, tax)
            TaxCard(v, estimate, tax, onYear = { year = it })
            Specs(d, prov)
            Sources(d, prov)
            Spacer(Modifier.height(24.dp))
        }
            // Once the hero scrolls away, keep the status-bar icons on a solid background.
            if (scroll.value > 0) {
                Box(Modifier.fillMaxWidth().windowInsetsTopHeight(WindowInsets.statusBars).background(cs.background.copy(alpha = 0.94f)))
            }
        }
        actions(d)
    }
}

private fun parseProvenance(json: String?): Map<String, String> =
    if (json.isNullOrBlank()) emptyMap()
    else runCatching { JSONObject(json).let { o -> o.keys().asSequence().associateWith { o.getString(it) } } }.getOrDefault(emptyMap())

// --- tiles ------------------------------------------------------------------------------------------

@Composable
private fun Tiles(v: VariantEntity, est: TaxEstimate, tax: TaxService) {
    val cycle = tax.cycleFor(est.registrationYear)
    val co2 = when (cycle) {
        Cycle.WLTP -> range(v.co2Wltp, v.co2WltpMax)
        Cycle.NEDC -> range(v.co2Nedc, v.co2NedcMax)
        null -> range(v.co2Wltp, v.co2WltpMax) ?: range(v.co2Nedc, v.co2NedcMax)
    }
    Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Tile(stringResource(R.string.detail_power), v.powerHp?.toString(), stringResource(R.string.unit_hp), Modifier.weight(1f))
            Tile(
                stringResource(R.string.detail_engine),
                if (v.engineCc > 0) Fmt.int(v.engineCc) else null,
                stringResource(R.string.unit_cc),
                Modifier.weight(1f),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Tile(stringResource(R.string.detail_co2), co2, stringResource(R.string.unit_gkm), Modifier.weight(1f))
            Tile(
                "${stringResource(R.string.detail_tax)} · ${stringResource(R.string.estimate)}",
                taxShort(est),
                stringResource(R.string.per_year),
                Modifier.weight(1f),
                accent = true,
            )
        }
    }
}

private fun range(lo: Int?, hi: Int?): String? = when {
    lo == null -> null
    hi == null || hi == lo -> "$lo"
    else -> "$lo–$hi"
}

private fun taxShort(e: TaxEstimate): String? {
    val lo = e.low as? TaxResult.Estimate ?: return null
    val hi = e.high as? TaxResult.Estimate
    return if (hi == null) Fmt.euros(lo.amountCents) else "${Fmt.euros(lo.amountCents)}–${Fmt.euros(hi.amountCents)}"
}

@Composable
private fun Tile(label: String, value: String?, unit: String, modifier: Modifier = Modifier, accent: Boolean = false) {
    val cs = MaterialTheme.colorScheme
    val bg = if (accent) cs.primaryContainer else cs.surfaceContainer
    val fg = if (accent) cs.onPrimaryContainer else cs.onSurface
    val shown = value ?: "—"
    Surface(
        color = bg,
        shape = RoundedCornerShape(16.dp),
        modifier = modifier.semantics(mergeDescendants = true) { contentDescription = "$label: $shown $unit" },
    ) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = if (accent) fg else cs.onSurfaceVariant, maxLines = 1)
            Row(verticalAlignment = Alignment.Bottom) {
                Text(shown, style = MaterialTheme.typography.headlineSmall, color = fg)
                if (value != null) {
                    Text(
                        " $unit",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (accent) fg else cs.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 3.dp),
                    )
                }
            }
        }
    }
}

// --- tax ---------------------------------------------------------------------------------------------

@Composable
private fun TaxCard(v: VariantEntity, est: TaxEstimate, tax: TaxService, onYear: (Int) -> Unit) {
    val cs = MaterialTheme.colorScheme
    val years = tax.yearsFor(v)
    val context = LocalContext.current
    SectionTitle(stringResource(R.string.section_tax))
    Surface(color = cs.surfaceContainer, shape = RoundedCornerShape(18.dp), modifier = Modifier.padding(horizontal = 16.dp).fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.registered_in), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                IconButton(onClick = { onYear(est.registrationYear - 1) }, enabled = est.registrationYear > years.first) {
                    Icon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, stringResource(R.string.prev_year))
                }
                Text(
                    "${est.registrationYear}",
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
                IconButton(onClick = { onYear(est.registrationYear + 1) }, enabled = est.registrationYear < years.last) {
                    Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, stringResource(R.string.next_year))
                }
            }
            HorizontalDivider(Modifier.padding(vertical = 8.dp), color = cs.outlineVariant)
            when (val low = est.low) {
                is TaxResult.Unavailable -> {
                    Text(stringResource(R.string.tax_unavailable), style = MaterialTheme.typography.titleMedium)
                    Text(reasonText(low.reason), style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
                }
                is TaxResult.Estimate -> {
                    val hi = est.high as? TaxResult.Estimate
                    Text(
                        if (hi == null) stringResource(R.string.tax_per_year, Fmt.euros(low.amountCents))
                        else stringResource(R.string.tax_range, Fmt.euros(low.amountCents), Fmt.euros(hi.amountCents)),
                        style = MaterialTheme.typography.headlineSmall,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                    Text(explain(low), style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
                    if (hi != null) Text(explain(hi), style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
                    if (TaxFlag.CUTOFF_YEAR in low.flags) {
                        Text(
                            stringResource(R.string.tax_cutoff_note),
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.tertiary,
                            modifier = Modifier.padding(top = 6.dp),
                        )
                    }
                }
            }
            Text(
                stringResource(R.string.tax_disclaimer, tax.config.version),
                style = MaterialTheme.typography.bodySmall,
                color = cs.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp),
            )
            tax.config.sources.firstOrNull()?.let { src ->
                TextButton(onClick = { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(src.url))) }) {
                    Text(stringResource(R.string.tax_source))
                    Icon(Icons.AutoMirrored.Outlined.OpenInNew, null, Modifier.padding(start = 6.dp).heightIn(max = 16.dp))
                }
            }
        }
    }
}

@Composable
private fun explain(r: TaxResult.Estimate): String = when (r) {
    is TaxResult.ByCc -> stringResource(
        R.string.tax_by_cc,
        "${Fmt.int(r.band.minCc)}–${r.band.maxCc?.let { Fmt.int(it) } ?: "∞"}",
    )
    is TaxResult.ByCo2 -> stringResource(R.string.tax_by_co2, r.gramsPerKm, r.cycle.name, Fmt.euros(r.band.centsPerGram.toLong()))
}

@Composable
private fun reasonText(r: UnavailableReason): String = stringResource(
    when (r) {
        UnavailableReason.YEAR_OUT_OF_RANGE -> R.string.tax_reason_year
        UnavailableReason.MISSING_CC -> R.string.tax_reason_cc
        UnavailableReason.MISSING_CO2_NEDC -> R.string.tax_reason_nedc
        UnavailableReason.MISSING_CO2_WLTP -> R.string.tax_reason_wltp
        UnavailableReason.CO2_OUT_OF_RANGE -> R.string.tax_reason_co2_range
        UnavailableReason.COMMERCIAL_VEHICLE -> R.string.tax_reason_commercial
        UnavailableReason.NO_ENGINE_FOR_CC_TABLE -> R.string.tax_reason_no_engine
    },
)

// --- specs ---------------------------------------------------------------------------------------------

@Composable
private fun Specs(d: CarDetail, prov: Map<String, String>) {
    val v = d.variant
    val unknown = stringResource(R.string.spec_unknown)
    val fuel = enumOrNull<Fuel>(v.fuel)
    val isHybrid = fuel == Fuel.HYBRID || fuel == Fuel.PLUG_IN_HYBRID
    val inferredGearbox = prov["transmission"] == "inferred-sibling"

    SectionTitle(stringResource(R.string.section_engine))
    SpecGroup {
        if (v.engineCc > 0) SpecRow(stringResource(R.string.spec_capacity), "${Fmt.int(v.engineCc)} ${stringResource(R.string.unit_cc)}")
        SpecRow(stringResource(R.string.spec_fuel), listOfNotNull(fuelLabel(v.fuel), v.fuelDetail).distinct().joinToString(" · "))
        SpecRow(
            stringResource(if (isHybrid) R.string.spec_engine_power else R.string.spec_power),
            if (v.powerHp != null && v.powerKw != null) stringResource(R.string.value_hp_kw, v.powerHp, v.powerKw) else unknown,
        )
        v.engineCode?.let { SpecRow(stringResource(R.string.spec_engine_code), it) }
        if (isHybrid) Note(stringResource(R.string.hybrid_power_note))
    }
    SectionTitle(stringResource(R.string.section_drivetrain))
    SpecGroup {
        val gearbox = listOfNotNull(transmissionLabel(v.transmission), v.gearbox).distinct().joinToString(" · ")
        SpecRow(stringResource(R.string.spec_gearbox), if (inferredGearbox) stringResource(R.string.inferred_suffix, gearbox) else gearbox)
        SpecRow(stringResource(R.string.spec_drive), drivetrainLabel(v.drivetrain) ?: unknown)
    }
    SectionTitle(stringResource(R.string.section_economy))
    SpecGroup {
        val g = stringResource(R.string.unit_gkm)
        val l = stringResource(R.string.unit_l100)
        SpecRow(stringResource(R.string.spec_co2_nedc), range(v.co2Nedc, v.co2NedcMax)?.let { "$it $g" } ?: unknown)
        SpecRow(stringResource(R.string.spec_co2_wltp), range(v.co2Wltp, v.co2WltpMax)?.let { "$it $g" } ?: unknown)
        SpecRow(stringResource(R.string.spec_cons_nedc), v.consumptionNedc?.let { "${Fmt.decimal(it)} $l" } ?: unknown)
        SpecRow(stringResource(R.string.spec_cons_wltp), v.consumptionWltp?.let { "${Fmt.decimal(it)} $l" } ?: unknown)
    }
    SectionTitle(stringResource(R.string.section_body))
    SpecGroup {
        SpecRow(stringResource(R.string.spec_body), bodyLabel(v.bodyType) ?: unknown)
        v.doors?.let { SpecRow(stringResource(R.string.spec_doors), "$it") }
        SpecRow(stringResource(R.string.spec_weight), v.weightKg?.let { "${Fmt.int(it)} ${stringResource(R.string.unit_kg)}" } ?: unknown)
        SpecRow(stringResource(R.string.spec_years), yearsText(v.yearFrom, v.yearTo))
    }
    if (d.editions.isNotEmpty()) {
        SectionTitle(stringResource(R.string.section_editions))
        SpecGroup { d.editions.forEach { SpecRow(it.name, listOfNotNull(it.yearFrom?.toString(), it.description).joinToString(" · ")) } }
    }
}

@Composable
private fun Sources(d: CarDetail, prov: Map<String, String>) {
    val context = LocalContext.current
    SectionTitle(stringResource(R.string.section_sources))
    SpecGroup {
        d.image?.takeIf { photoUrl(it.path) != null }?.let { img ->
            TextButton(onClick = { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(img.sourceUrl))) }) {
                Text(
                    stringResource(R.string.photo_credit, img.author ?: stringResource(R.string.photo_unknown_author), img.license ?: ""),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
        d.sources.forEach { s ->
            Text(
                stringResource(R.string.source_line, s.name, s.license ?: ""),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 4.dp),
            )
        }
        prov.values.filter { it.startsWith("curated:") }.distinct().forEach { p ->
            val url = p.removePrefix("curated:")
            TextButton(onClick = { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }) {
                Text(url, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 8.dp).semantics { heading() },
    )
}

@Composable
private fun SpecGroup(content: @Composable () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier.padding(horizontal = 16.dp).fillMaxWidth(),
    ) { Column(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) { content() } }
}

@Composable
private fun SpecRow(label: String, value: String) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 44.dp).semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, modifier = Modifier.padding(start = 12.dp))
    }
}

@Composable
private fun Note(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 8.dp))
}
