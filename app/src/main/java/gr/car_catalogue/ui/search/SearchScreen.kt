package gr.car_catalogue.ui.search

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material.icons.outlined.Sort
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.paging.LoadState
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.compose.itemKey
import gr.car_catalogue.R
import gr.car_catalogue.data.catalogue.SearchFilters
import gr.car_catalogue.data.catalogue.SortOrder
import gr.car_catalogue.ui.LocalAppContainer
import gr.car_catalogue.ui.components.EmptyState
import gr.car_catalogue.ui.components.Fmt
import gr.car_catalogue.ui.components.VariantCard
import gr.car_catalogue.ui.components.VariantCardSkeleton
import gr.car_catalogue.ui.components.bodyLabel
import gr.car_catalogue.ui.components.drivetrainLabel
import gr.car_catalogue.ui.components.fuelLabel
import gr.car_catalogue.ui.components.transmissionLabel
import kotlinx.coroutines.launch

@Composable
fun SearchScreen(
    initialText: String,
    initialFilters: SearchFilters,
    openFilters: Boolean,
    onBack: () -> Unit,
    onOpenCar: (String) -> Unit,
) {
    val container = LocalAppContainer.current
    val vm: SearchViewModel = viewModel { SearchViewModel(container.catalogue, initialText, initialFilters) }
    val text by vm.text.collectAsStateWithLifecycle()
    val filters by vm.filters.collectAsStateWithLifecycle()
    val sort by vm.sort.collectAsStateWithLifecycle()
    val count by vm.count.collectAsStateWithLifecycle()
    val brands by vm.brands.collectAsStateWithLifecycle()
    val items = vm.results.collectAsLazyPagingItems()
    var showFilters by rememberSaveable { mutableStateOf(openFilters) }
    val focus = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) { if (initialText.isEmpty() && !openFilters) focus.requestFocus() }

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 8.dp, top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.action_back)) }
            TextField(
                value = text,
                onValueChange = { vm.setText(it); scope.launch { listState.scrollToItem(0) } },
                placeholder = { Text(stringResource(R.string.search_hint)) },
                singleLine = true,
                shape = CircleShape,
                colors = TextFieldDefaults.colors(
                    focusedIndicatorColor = androidx.compose.ui.graphics.Color.Transparent,
                    unfocusedIndicatorColor = androidx.compose.ui.graphics.Color.Transparent,
                ),
                trailingIcon = {
                    if (text.isNotEmpty()) {
                        IconButton(onClick = { vm.setText("") }) { Icon(Icons.Outlined.Close, stringResource(R.string.search_clear)) }
                    }
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                modifier = Modifier.weight(1f).focusRequester(focus),
            )
            IconButton(onClick = { showFilters = true }) {
                BadgedBox(badge = { if (filters.activeCount > 0) Badge { Text("${filters.activeCount}") } }) {
                    Icon(Icons.Outlined.Tune, stringResource(R.string.action_filters))
                }
            }
        }
        ActiveFilters(filters, brands.associate { it.id to it.name }, onChange = vm::setFilters)
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                count?.let { pluralStringResource(R.plurals.variants, it, Fmt.int(it)) } ?: stringResource(R.string.loading),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            SortMenu(sort, vm::setSort)
        }
        Box(Modifier.weight(1f)) {
            val refreshing = items.loadState.refresh is LoadState.Loading
            when {
                refreshing && items.itemCount == 0 -> LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    userScrollEnabled = false,
                ) { items(6) { VariantCardSkeleton() } }
                !refreshing && items.itemCount == 0 -> EmptyState(
                    icon = Icons.Outlined.SearchOff,
                    title = stringResource(R.string.empty_results_title),
                    body = stringResource(R.string.empty_results_body),
                )
                else -> LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(items.itemCount, key = items.itemKey { it.id }) { i ->
                        val row = items[i]
                        if (row != null) {
                            VariantCard(row, onClick = { focusManager.clearFocus(); keyboard?.hide(); onOpenCar(row.id) })
                        } else {
                            VariantCardSkeleton()
                        }
                    }
                }
            }
        }
    }

    if (showFilters) {
        FilterSheet(
            initial = filters,
            brands = brands,
            countFor = vm::countFor,
            onApply = { vm.setFilters(it); showFilters = false; scope.launch { listState.scrollToItem(0) } },
            onDismiss = { showFilters = false },
        )
    }
}

@Composable
private fun SortMenu(sort: SortOrder, onSort: (SortOrder) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val labels = mapOf(
        SortOrder.POPULAR to R.string.sort_popular,
        SortOrder.NEWEST to R.string.sort_newest,
        SortOrder.NAME to R.string.sort_name,
        SortOrder.POWER to R.string.sort_power,
    )
    Box {
        TextButton(onClick = { open = true }) {
            Icon(Icons.Outlined.Sort, null, modifier = Modifier.padding(end = 6.dp))
            Text(stringResource(labels.getValue(sort)))
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            labels.forEach { (s, l) ->
                DropdownMenuItem(text = { Text(stringResource(l)) }, onClick = { onSort(s); open = false })
            }
        }
    }
}

/** Removable chips for every active filter. */
@Composable
private fun ActiveFilters(f: SearchFilters, brandNames: Map<String, String>, onChange: (SearchFilters) -> Unit) {
    data class Chip(val label: String, val clear: () -> SearchFilters)
    val chips = buildList {
        f.brandIds.forEach { id -> add(Chip(brandNames[id] ?: id) { f.copy(brandIds = f.brandIds - id) }) }
        if (f.yearFrom != SearchFilters.MIN_YEAR || f.yearTo != SearchFilters.MAX_YEAR) {
            add(Chip("${f.yearFrom}–${f.yearTo}") { f.copy(yearFrom = SearchFilters.MIN_YEAR, yearTo = SearchFilters.MAX_YEAR) })
        }
        f.fuels.forEach { v -> add(Chip(fuelLabel(v.name)!!) { f.copy(fuels = f.fuels - v) }) }
        f.transmissions.forEach { v -> add(Chip(transmissionLabel(v.name)!!) { f.copy(transmissions = f.transmissions - v) }) }
        f.bodies.forEach { v -> add(Chip(bodyLabel(v.name)!!) { f.copy(bodies = f.bodies - v) }) }
        f.drivetrains.forEach { v -> add(Chip(drivetrainLabel(v.name)!!) { f.copy(drivetrains = f.drivetrains - v) }) }
        if (f.ccMin != null || f.ccMax != null) {
            add(Chip("${Fmt.int(f.ccMin ?: 0)}–${f.ccMax?.let { Fmt.int(it) } ?: "∞"} ${stringResource(R.string.unit_cc)}") { f.copy(ccMin = null, ccMax = null) })
        }
        if (f.hpMin != null || f.hpMax != null) {
            add(Chip("${f.hpMin ?: 0}–${f.hpMax ?: "∞"} ${stringResource(R.string.unit_hp)}") { f.copy(hpMin = null, hpMax = null) })
        }
    }
    if (chips.isEmpty()) return
    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(chips) { c ->
            InputChip(
                selected = true,
                onClick = { onChange(c.clear()) },
                label = { Text(c.label) },
                trailingIcon = { Icon(Icons.Outlined.Close, null, Modifier.padding(start = 2.dp)) },
            )
        }
        item {
            TextButton(onClick = { onChange(SearchFilters()) }) { Text(stringResource(R.string.action_clear_filters)) }
        }
    }
}
