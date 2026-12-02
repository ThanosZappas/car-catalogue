package gr.car_catalogue.data.catalogue

import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import kotlinx.coroutines.flow.Flow

/** A car's page: the variant plus everything around it. */
data class CarDetail(
    val variant: VariantEntity,
    val brand: BrandEntity,
    val model: ModelEntity,
    val editions: List<EditionEntity>,
    val sources: List<SourceEntity>,
    val image: ImageEntity?,
)

class CatalogueRepository(private val db: CatalogueDatabase) {

    private val dao get() = db.catalogueDao()

    fun brands(): Flow<List<BrandEntity>> = db.brandDao().observeAll()

    suspend fun brand(id: String): BrandEntity? = db.brandDao().get(id)

    fun search(text: String, filters: SearchFilters, sort: SortOrder): Flow<PagingData<VariantRow>> =
        Pager(PagingConfig(pageSize = 40, prefetchDistance = 20, enablePlaceholders = false)) {
            dao.search(SearchSql.rows(text, filters, sort))
        }.flow

    suspend fun count(text: String, filters: SearchFilters): Int = dao.count(SearchSql.count(text, filters))

    /** Most common variant matching [text], or null. */
    suspend fun firstMatch(text: String): VariantRow? =
        dao.searchList(SearchSql.rows(text, SearchFilters(), SortOrder.POPULAR, limit = 1)).firstOrNull()

    fun models(brandId: String): Flow<List<ModelEntity>> = dao.modelsOfBrand(brandId)

    fun popularModels(limit: Int = 12): Flow<List<ModelEntity>> = dao.popularModels(limit)

    suspend fun model(id: String): ModelEntity? = dao.model(id)

    fun variantsOfModel(modelId: String): Flow<List<VariantRow>> = dao.variantsOfModel(modelId)

    suspend fun detail(variantId: String): CarDetail? {
        val v = dao.variant(variantId) ?: return null
        val brand = db.brandDao().get(v.brandId) ?: return null
        val model = dao.model(v.modelId) ?: return null
        val sourceIds = v.sourceIds.split(',').map { it.trim() }.filter { it.isNotEmpty() }
        val image = v.generationId?.let { dao.imageFor(it, v.bodyType) }
        return CarDetail(v, brand, model, dao.editionsOfVariant(v.id), dao.sources(sourceIds), image)
    }

    suspend fun variants(ids: List<String>): List<VariantEntity> =
        ids.chunked(500).flatMap { dao.variants(it) }

    /** List rows for saved cars, keyed by id; ids no longer in the catalogue are simply absent. */
    suspend fun rows(ids: List<String>): Map<String, VariantRow> =
        ids.distinct().chunked(500).flatMap { dao.variantRows(it) }.associateBy { it.id }
}
