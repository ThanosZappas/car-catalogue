package gr.car_catalogue.data.user

import android.content.Context
import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

/*
 * The user's own data: favourites, lists and the two compare slots. Kept apart from the catalogue
 * so a catalogue refresh never touches it. Cars are referenced by catalogue variant id, with a
 * copy of the car's name ("label") so an entry stays readable even if a data update drops the id.
 */

@Entity(tableName = "favourite")
data class FavouriteEntity(
    @PrimaryKey @ColumnInfo(name = "variant_id") val variantId: String,
    val label: String,
    @ColumnInfo(name = "added_at") val addedAt: Long,
)

@Entity(tableName = "car_list")
data class CarListEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
)

@Entity(
    tableName = "list_item",
    primaryKeys = ["list_id", "variant_id"],
    foreignKeys = [ForeignKey(CarListEntity::class, ["id"], ["list_id"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("variant_id")],
)
data class ListItemEntity(
    @ColumnInfo(name = "list_id") val listId: Long,
    @ColumnInfo(name = "variant_id") val variantId: String,
    val label: String,
    @ColumnInfo(name = "added_at") val addedAt: Long,
)

/** Slot 0 and 1 of the compare screen. */
@Entity(tableName = "compare_slot")
data class CompareSlotEntity(
    @PrimaryKey val slot: Int,
    @ColumnInfo(name = "variant_id") val variantId: String,
    val label: String,
)

data class CarListSummary(
    val id: Long,
    val name: String,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
    @ColumnInfo(name = "item_count") val itemCount: Int,
)

@Dao
interface UserDao {
    // Favourites
    @Query("SELECT * FROM favourite ORDER BY added_at DESC")
    fun favourites(): Flow<List<FavouriteEntity>>

    @Query("SELECT EXISTS(SELECT 1 FROM favourite WHERE variant_id = :variantId)")
    fun isFavourite(variantId: String): Flow<Boolean>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addFavourite(f: FavouriteEntity)

    @Query("DELETE FROM favourite WHERE variant_id = :variantId")
    suspend fun removeFavourite(variantId: String)

    // Lists
    @Query(
        """SELECT l.id, l.name, l.updated_at, COUNT(i.variant_id) AS item_count
           FROM car_list l LEFT JOIN list_item i ON i.list_id = l.id
           GROUP BY l.id ORDER BY l.updated_at DESC"""
    )
    fun lists(): Flow<List<CarListSummary>>

    @Query("SELECT * FROM car_list ORDER BY name COLLATE NOCASE")
    suspend fun allLists(): List<CarListEntity>

    @Query("SELECT * FROM car_list WHERE id = :id")
    fun list(id: Long): Flow<CarListEntity?>

    @Query("SELECT * FROM car_list WHERE name = :name COLLATE NOCASE LIMIT 1")
    suspend fun listByName(name: String): CarListEntity?

    @Insert
    suspend fun insertList(l: CarListEntity): Long

    @Query("UPDATE car_list SET name = :name, updated_at = :now WHERE id = :id")
    suspend fun renameList(id: Long, name: String, now: Long)

    @Query("DELETE FROM car_list WHERE id = :id")
    suspend fun deleteList(id: Long)

    @Query("SELECT * FROM list_item WHERE list_id = :listId ORDER BY added_at DESC")
    fun items(listId: Long): Flow<List<ListItemEntity>>

    @Query("SELECT * FROM list_item WHERE list_id = :listId ORDER BY added_at DESC")
    suspend fun itemsNow(listId: Long): List<ListItemEntity>

    @Query("SELECT list_id FROM list_item WHERE variant_id = :variantId")
    fun listsContaining(variantId: String): Flow<List<Long>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertItem(i: ListItemEntity)

    @Query("DELETE FROM list_item WHERE list_id = :listId AND variant_id = :variantId")
    suspend fun deleteItem(listId: Long, variantId: String)

    @Query("UPDATE car_list SET updated_at = :now WHERE id = :id")
    suspend fun touch(id: Long, now: Long)

    @Transaction
    suspend fun addItem(i: ListItemEntity) {
        insertItem(i)
        touch(i.listId, i.addedAt)
    }

    // Compare
    @Query("SELECT * FROM compare_slot ORDER BY slot")
    fun compareSlots(): Flow<List<CompareSlotEntity>>

    @Query("SELECT * FROM compare_slot ORDER BY slot")
    suspend fun compareSlotsNow(): List<CompareSlotEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun setCompareSlot(s: CompareSlotEntity)

    @Query("DELETE FROM compare_slot WHERE slot = :slot")
    suspend fun clearCompareSlot(slot: Int)
}

@Database(
    entities = [FavouriteEntity::class, CarListEntity::class, ListItemEntity::class, CompareSlotEntity::class],
    version = 1,
    exportSchema = true,
)
abstract class UserDatabase : RoomDatabase() {
    abstract fun dao(): UserDao

    companion object {
        const val NAME = "user.db"

        // No fallbackToDestructiveMigration: this holds the user's data, so future schema
        // changes must ship real migrations.
        fun open(context: Context): UserDatabase =
            Room.databaseBuilder(context, UserDatabase::class.java, NAME).build()
    }
}
