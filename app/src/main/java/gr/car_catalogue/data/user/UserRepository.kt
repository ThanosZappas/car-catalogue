package gr.car_catalogue.data.user

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** A car as stored in the user's data: catalogue id plus a readable copy of its name. */
@Serializable
data class SavedCar(val variantId: String, val label: String)

/** File format for "Export lists". Versioned so later app versions can still read old files. */
@Serializable
data class ListsExport(
    val app: String = APP,
    val format: Int = FORMAT,
    val exportedAt: Long,
    val favourites: List<SavedCar>,
    val lists: List<ExportedList>,
) {
    @Serializable
    data class ExportedList(val name: String, val cars: List<SavedCar>)

    companion object {
        const val APP = "car-catalogue"
        const val FORMAT = 1
    }
}

data class ImportResult(val favouritesAdded: Int, val listsCreated: Int, val carsAdded: Int)

class UserRepository(private val db: UserDatabase, private val clock: () -> Long = System::currentTimeMillis) {

    private val dao get() = db.dao()
    private val json = Json { ignoreUnknownKeys = true; prettyPrint = true; encodeDefaults = true }

    // Favourites
    fun favourites(): Flow<List<FavouriteEntity>> = dao.favourites()
    fun isFavourite(variantId: String): Flow<Boolean> = dao.isFavourite(variantId)

    suspend fun setFavourite(car: SavedCar, favourite: Boolean) {
        if (favourite) dao.addFavourite(FavouriteEntity(car.variantId, car.label, clock()))
        else dao.removeFavourite(car.variantId)
    }

    // Lists
    fun lists(): Flow<List<CarListSummary>> = dao.lists()
    fun list(id: Long): Flow<CarListEntity?> = dao.list(id)
    fun items(listId: Long): Flow<List<ListItemEntity>> = dao.items(listId)
    fun listsContaining(variantId: String): Flow<List<Long>> = dao.listsContaining(variantId)

    suspend fun createList(name: String): Long {
        val now = clock()
        return dao.insertList(CarListEntity(name = name.trim(), createdAt = now, updatedAt = now))
    }

    suspend fun renameList(id: Long, name: String) = dao.renameList(id, name.trim(), clock())
    suspend fun deleteList(id: Long) = dao.deleteList(id)

    suspend fun addToList(listId: Long, car: SavedCar) = dao.addItem(ListItemEntity(listId, car.variantId, car.label, clock()))
    suspend fun removeFromList(listId: Long, variantId: String) {
        dao.deleteItem(listId, variantId)
        dao.touch(listId, clock())
    }

    // Compare
    fun compareSlots(): Flow<List<CompareSlotEntity>> = dao.compareSlots()

    /** Puts the car in the first empty slot, or replaces slot 1 when both are taken. Returns the slot. */
    suspend fun addToCompare(car: SavedCar): Int {
        val slots = dao.compareSlotsNow()
        slots.firstOrNull { it.variantId == car.variantId }?.let { return it.slot }
        val slot = (0..1).firstOrNull { s -> slots.none { it.slot == s } } ?: 1
        dao.setCompareSlot(CompareSlotEntity(slot, car.variantId, car.label))
        return slot
    }

    suspend fun clearCompare(slot: Int) = dao.clearCompareSlot(slot)

    // Export / import
    suspend fun exportJson(): String {
        val favourites = dao.favourites().first().map { SavedCar(it.variantId, it.label) }
        val lists = dao.allLists().map { l ->
            ListsExport.ExportedList(l.name, dao.itemsNow(l.id).map { SavedCar(it.variantId, it.label) })
        }
        return json.encodeToString(ListsExport.serializer(), ListsExport(exportedAt = clock(), favourites = favourites, lists = lists))
    }

    /**
     * Merges a previously exported file: favourites are added, lists with the same name (ignoring
     * case) get the missing cars, other lists are created. Nothing is deleted.
     * @throws IllegalArgumentException if the file is not a Car Catalogue export.
     */
    suspend fun importJson(text: String): ImportResult {
        val data = runCatching { json.decodeFromString(ListsExport.serializer(), text) }
            .getOrElse { throw IllegalArgumentException("Not a Car Catalogue lists file", it) }
        require(data.app == ListsExport.APP) { "Not a Car Catalogue lists file" }
        require(data.format <= ListsExport.FORMAT) { "File made by a newer version of the app" }
        val existingFav = dao.favourites().first().map { it.variantId }.toSet()
        var favAdded = 0
        data.favourites.filter { it.variantId !in existingFav }.forEach {
            dao.addFavourite(FavouriteEntity(it.variantId, it.label, clock())); favAdded++
        }
        var listsCreated = 0
        var carsAdded = 0
        for (l in data.lists) {
            val name = l.name.trim().ifEmpty { continue }
            val id = dao.listByName(name)?.id ?: createList(name).also { listsCreated++ }
            val have = dao.itemsNow(id).map { it.variantId }.toSet()
            l.cars.filter { it.variantId !in have }.forEach { addToList(id, it); carsAdded++ }
        }
        return ImportResult(favAdded, listsCreated, carsAdded)
    }
}

