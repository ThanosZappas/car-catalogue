package gr.car_catalogue.ui.search

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import gr.car_catalogue.R
import gr.car_catalogue.data.catalogue.BodyType
import gr.car_catalogue.data.catalogue.BrandEntity
import gr.car_catalogue.data.catalogue.Drivetrain
import gr.car_catalogue.data.catalogue.Fuel
import gr.car_catalogue.data.catalogue.SearchFilters
import gr.car_catalogue.data.catalogue.Transmission
import gr.car_catalogue.ui.components.Fmt
import kotlin.math.roundToInt

/** Filter editor in a bottom sheet. Changes are a draft until "Show N variants" is tapped. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun FilterSheet(
    initial: SearchFilters,
    brands: List<BrandEntity>,
    countFor: suspend (SearchFilters) -> Int,
    onApply: (SearchFilters) -> Unit,
    onDismiss: () -> Unit,
) {
    var draft by remember { mutableStateOf(initial) }
    var count by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(draft) { count = countFor(draft) }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.filters_title), style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                TextButton(onClick = { draft = SearchFilters() }) { Text(stringResource(R.string.filters_reset)) }
            }
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                Section(R.string.filter_brand) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        brands.forEach { b ->
                            FilterChip(
                                selected = b.id in draft.brandIds,
                                onClick = { draft = draft.copy(brandIds = draft.brandIds.toggle(b.id)) },
                                label = { Text(b.name) },
                            )
                        }
                    }
                }
                Section(R.string.filter_years, value = "${draft.yearFrom} – ${draft.yearTo}") {
                    RangeSlider(
                        value = draft.yearFrom.toFloat()..draft.yearTo.toFloat(),
                        onValueChange = { r -> draft = draft.copy(yearFrom = r.start.roundToInt(), yearTo = r.endInclusive.roundToInt()) },
                        valueRange = SearchFilters.MIN_YEAR.toFloat()..SearchFilters.MAX_YEAR.toFloat(),
                        steps = SearchFilters.MAX_YEAR - SearchFilters.MIN_YEAR - 1,
                        modifier = Modifier.semantics { stateDescription = "${draft.yearFrom} – ${draft.yearTo}" },
                    )
                }
                EnumChips(R.string.filter_fuel, Fuel.entries, draft.fuels, { it.label }) { draft = draft.copy(fuels = draft.fuels.toggle(it)) }
                EnumChips(R.string.filter_transmission, Transmission.entries, draft.transmissions, { it.label }) {
                    draft = draft.copy(transmissions = draft.transmissions.toggle(it))
                }
                EnumChips(R.string.filter_body, BodyType.entries, draft.bodies, { it.label }) { draft = draft.copy(bodies = draft.bodies.toggle(it)) }
                EnumChips(R.string.filter_drivetrain, Drivetrain.entries, draft.drivetrains, { it.label }) {
                    draft = draft.copy(drivetrains = draft.drivetrains.toggle(it))
                }
                val ccLo = draft.ccMin ?: 0
                val ccHi = draft.ccMax ?: SearchFilters.CC_MAX
                Section(R.string.filter_cc, value = rangeText(draft.ccMin, draft.ccMax, R.string.range_cc)) {
                    RangeSlider(
                        value = ccLo.toFloat()..ccHi.toFloat(),
                        onValueChange = { r ->
                            val lo = (r.start / 100).roundToInt() * 100
                            val hi = (r.endInclusive / 100).roundToInt() * 100
                            draft = draft.copy(ccMin = lo.takeIf { it > 0 }, ccMax = hi.takeIf { it < SearchFilters.CC_MAX })
                        },
                        valueRange = 0f..SearchFilters.CC_MAX.toFloat(),
                    )
                }
                val hpLo = draft.hpMin ?: 0
                val hpHi = draft.hpMax ?: SearchFilters.HP_MAX
                Section(R.string.filter_hp, value = rangeText(draft.hpMin, draft.hpMax, R.string.range_hp)) {
                    RangeSlider(
                        value = hpLo.toFloat()..hpHi.toFloat(),
                        onValueChange = { r ->
                            val lo = (r.start / 10).roundToInt() * 10
                            val hi = (r.endInclusive / 10).roundToInt() * 10
                            draft = draft.copy(hpMin = lo.takeIf { it > 0 }, hpMax = hi.takeIf { it < SearchFilters.HP_MAX })
                        },
                        valueRange = 0f..SearchFilters.HP_MAX.toFloat(),
                    )
                }
                Spacer(Modifier.height(8.dp))
            }
            val label = stringResource(R.string.filter_show_results, count?.let { Fmt.int(it) } ?: "…")
            Button(
                onClick = { onApply(draft) },
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(vertical = 4.dp).semantics { contentDescription = label },
            ) { Text(label) }
            Spacer(Modifier.navigationBarsPadding().height(12.dp))
        }
    }
}

@Composable
private fun rangeText(lo: Int?, hi: Int?, @StringRes res: Int): String =
    if (lo == null && hi == null) stringResource(R.string.range_any)
    else stringResource(res, Fmt.int(lo ?: 0), hi?.let { Fmt.int(it) } ?: "∞")

@Composable
private fun Section(@StringRes title: Int, value: String? = null, content: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(title), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
        if (value != null) Text(value, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
    }
    content()
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun <E> EnumChips(
    @StringRes title: Int,
    values: List<E>,
    selected: Set<E>,
    label: (E) -> Int,
    onToggle: (E) -> Unit,
) {
    Section(title) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            values.forEach { v ->
                FilterChip(selected = v in selected, onClick = { onToggle(v) }, label = { Text(stringResource(label(v))) })
            }
        }
    }
}

private fun <T> Set<T>.toggle(v: T): Set<T> = if (v in this) this - v else this + v
