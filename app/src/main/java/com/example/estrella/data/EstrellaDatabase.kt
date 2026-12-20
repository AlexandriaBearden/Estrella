package com.example.estrella.data

import android.content.Context
import androidx.room.*
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "trips")
data class Trip(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val dates: String,
    val budgetUsd: Int,
    val currency: String,
    val active: Boolean = true,
    val demo: Boolean = false
)

enum class ExpenseCategory(val label: String) {
    FOOD("Food & drink"), TRANSPORT("Transport"), LODGING("Lodging"),
    SHOPPING("Shopping"), ACTIVITIES("Activities"), GROCERIES("Groceries"),
    HEALTH("Health"), FEES("Fees"), OTHER("Other")
}

@Entity(tableName = "expenses",
    foreignKeys = [ForeignKey(entity = Trip::class, parentColumns = ["id"],
        childColumns = ["tripId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("tripId")])
data class Expense(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val tripId: Long,
    val title: String,
    val amount: String,
    val currency: String,
    val cents: Long,
    val createdAt: Long = System.currentTimeMillis(),
    val category: ExpenseCategory? = null,
    val description: String? = null
)

data class TripHistory(
    @Embedded val trip: Trip,
    @Relation(parentColumn = "id", entityColumn = "tripId") val expenses: List<Expense>
) {
    val remainingCents: Long get() = trip.budgetUsd * 100L - expenses.sumOf { it.cents }
}

val tokyo = Trip(name = "Tokyo", dates = "Mar 12 – 20", budgetUsd = 2000, currency = "JPY", demo = true)
fun sampleExpenses(id: Long) = listOf(
    Expense(tripId = id, title = "Hotel", amount = "43350", currency = "JPY", cents = 28900, category = ExpenseCategory.LODGING),
    Expense(tripId = id, title = "Shopping", amount = "7500", currency = "JPY", cents = 5000, category = ExpenseCategory.SHOPPING),
    Expense(tripId = id, title = "Metro", amount = "450", currency = "JPY", cents = 300, category = ExpenseCategory.TRANSPORT),
    Expense(tripId = id, title = "Ramen", amount = "1200", currency = "JPY", cents = 800, category = ExpenseCategory.FOOD)
)

@Dao
abstract class TripDao {
    @Query("SELECT * FROM trips ORDER BY active DESC, id DESC")
    @Transaction
    abstract fun observe(): Flow<List<TripHistory>>

    @Query("SELECT COUNT(*) FROM sqlite_sequence WHERE name = 'trips'")
    protected abstract suspend fun hasTripSequence(): Int

    @Insert
    protected abstract suspend fun insert(trip: Trip): Long

    @Insert
    abstract suspend fun record(expense: Expense)

    @Query("UPDATE expenses SET title = :title, amount = :amount, cents = :cents, category = :category, description = :description WHERE id = :id AND tripId = :tripId")
    protected abstract suspend fun updateRow(id: Long, tripId: Long, title: String, amount: String, cents: Long,
        category: ExpenseCategory?, description: String?): Int

    suspend fun edit(item: Expense) {
        require(item.title.isNotBlank() && item.cents > 0 && item.amount.toBigDecimal().signum() > 0)
        check(updateRow(item.id, item.tripId, item.title.trim(), item.amount, item.cents,
            item.category, item.description?.trim()?.ifEmpty { null }) == 1)
    }

    @Query("DELETE FROM expenses WHERE id = :id AND tripId = :tripId")
    protected abstract suspend fun deleteRow(id: Long, tripId: Long): Int

    suspend fun remove(item: Expense) {
        check(deleteRow(item.id, item.tripId) == 1)
    }

    @Query("UPDATE trips SET budgetUsd = :budget WHERE id = :id")
    abstract suspend fun setBudget(id: Long, budget: Int)

    @Query("UPDATE trips SET name=:name, dates=:dates, currency=:currency, budgetUsd=:budget WHERE id=:id")
    protected abstract suspend fun updateTrip(id: Long, name: String, dates: String, currency: String, budget: Int): Int

    suspend fun editTrip(trip: Trip) {
        require(trip.name.isNotBlank() && trip.budgetUsd > 0)
        check(updateTrip(trip.id, trip.name.trim(), trip.dates.trim(), trip.currency, trip.budgetUsd) == 1)
    }

    @Query("DELETE FROM trips WHERE id=:id AND (SELECT COUNT(*) FROM expenses WHERE tripId=:id)=:expenseCount")
    protected abstract suspend fun deleteRowForTrip(id: Long, expenseCount: Int): Int

    @Query("UPDATE trips SET active=1 WHERE id=(SELECT MAX(id) FROM trips) AND NOT EXISTS (SELECT 1 FROM trips WHERE active=1)")
    protected abstract suspend fun ensureSelection()

    @Transaction
    open suspend fun deleteTrip(id: Long, expenseCount: Int) {
        check(deleteRowForTrip(id, expenseCount) == 1)
        ensureSelection()
    }

    @Query("UPDATE trips SET active = 0 WHERE active = 1")
    protected abstract suspend fun clearSelection()

    @Query("UPDATE trips SET active = 1 WHERE id = :id")
    protected abstract suspend fun activate(id: Long): Int

    @Transaction
    open suspend fun select(id: Long) {
        clearSelection()
        check(activate(id) == 1)
    }

    @Transaction
    open suspend fun create(trip: Trip): Long {
        require(trip.name.isNotBlank() && trip.budgetUsd > 0)
        clearSelection()
        return insert(trip.copy(active = true))
    }

    @Transaction
    open suspend fun initialize() {
        // AUTOINCREMENT keeps this row even after the last trip is deleted.
        if (hasTripSequence() != 0) return
        val id = insert(tokyo)
        sampleExpenses(id).forEach { record(it) }
    }
}

@Database(entities = [Trip::class, Expense::class], version = 2, exportSchema = true)
abstract class EstrellaDatabase : RoomDatabase() {
    abstract fun trips(): TripDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE expenses ADD COLUMN category TEXT")
                db.execSQL("ALTER TABLE expenses ADD COLUMN description TEXT")
            }
        }

        @Volatile private var instance: EstrellaDatabase? = null
        fun get(context: Context): EstrellaDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext,
                EstrellaDatabase::class.java, "estrella.db").addMigrations(MIGRATION_1_2).build().also { instance = it }
        }
    }
}
