package gr.car_catalogue.ui.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.PagingData
import androidx.paging.cachedIn
import gr.car_catalogue.data.catalogue.BrandEntity
import gr.car_catalogue.data.catalogue.CatalogueRepository
import gr.car_catalogue.data.catalogue.SearchFilters
import gr.car_catalogue.data.catalogue.SortOrder
import gr.car_catalogue.data.catalogue.VariantRow
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn

private data class Criteria(val text: String, val filters: SearchFilters, val sort: SortOrder)

@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
class SearchViewModel(
    private val repo: CatalogueRepository,
    initialText: String,
    initialFilters: SearchFilters,
) : ViewModel() {

    private val _text = MutableStateFlow(initialText)
    val text: StateFlow<String> = _text.asStateFlow()

    private val _filters = MutableStateFlow(initialFilters)
    val filters: StateFlow<SearchFilters> = _filters.asStateFlow()

    private val _sort = MutableStateFlow(SortOrder.POPULAR)
    val sort: StateFlow<SortOrder> = _sort.asStateFlow()

    val brands: StateFlow<List<BrandEntity>> =
        repo.brands().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    // Typing is debounced; filter and sort changes apply at once (the text value is already settled).
    private val criteria: Flow<Criteria> = combine(_text.debounce(180), _filters, _sort) { t, f, s -> Criteria(t.trim(), f, s) }
        .distinctUntilChanged()

    val results: Flow<PagingData<VariantRow>> =
        criteria.flatMapLatest { repo.search(it.text, it.filters, it.sort) }.cachedIn(viewModelScope)

    val count: StateFlow<Int?> = criteria.mapLatest { repo.count(it.text, it.filters) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun setText(t: String) { _text.value = t }
    fun setFilters(f: SearchFilters) { _filters.value = f }
    fun setSort(s: SortOrder) { _sort.value = s }

    /** Live count for the filter sheet's "Show N variants" button, before the filters are applied. */
    suspend fun countFor(f: SearchFilters): Int = repo.count(_text.value.trim(), f)
}
