package gr.car_catalogue.data.catalogue

import kotlinx.coroutines.flow.Flow

class CatalogueRepository(private val db: CatalogueDatabase) {

    fun brands(): Flow<List<BrandEntity>> = db.brandDao().observeAll()

    suspend fun brand(id: String): BrandEntity? = db.brandDao().get(id)
}
