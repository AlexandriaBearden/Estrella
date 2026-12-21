package com.example.estrella

import androidx.room.Room
import com.example.estrella.ui.dashboard.revisedCents
import com.example.estrella.data.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], manifest = Config.NONE)
class PersistenceTest {
    @Test fun reopenedDatabaseKeepsSelectionBudgetAndAmounts() = runBlocking {
        val app = RuntimeEnvironment.getApplication()
        val file = "persistence-test.db"
        fun open() = Room.databaseBuilder(app, EstrellaDatabase::class.java, file).build()
        app.deleteDatabase(file)
        val first = open()
        val dao = first.trips()
        dao.initialize()
        val demo = dao.observe().first().single()
        assertEquals(165000L, demo.remainingMinor)
        val id = dao.create(Trip(name = "Paris", dates = "May", budget = 900, currency = "EUR"))
        dao.setBudget(id, 1200)
        dao.record(Expense(tripId = id, title = "Lunch", amount = "12.90", currency = "EUR", cents = 1433))
        dao.select(demo.trip.id)
        first.close()

        val reopened = open()
        try {
            val saved = reopened.trips()
            saved.initialize()
            val trips = saved.observe().first()
            assertEquals(2, trips.size)
            assertEquals(demo.trip.id, trips.single { it.trip.active }.trip.id)
            assertEquals(4, trips.first().expenses.size)
            saved.select(id)
            val paris = saved.observe().first().first()
            assertEquals("Paris", paris.trip.name)
            assertEquals("May", paris.trip.dates)
            assertEquals(1200, paris.trip.budget)
            assertEquals("12.90", paris.expenses.single().amount)
            assertEquals("EUR", paris.expenses.single().currency)
            assertEquals(118567L, paris.remainingMinor)
            val original = paris.expenses.single()
            assertNull(original.revisedCents("0"))
            assertNull(original.revisedCents("9.123"))
            val updated = original.copy(title = "Dinner", amount = "25.80",
                cents = requireNotNull(original.revisedCents("25,80")))
            saved.edit(updated)
            val changed = saved.observe().first().first()
            assertEquals("Dinner", changed.expenses.single().title)
            assertEquals(117134L, changed.remainingMinor)
            saved.remove(updated)
            val finalTrips = saved.observe().first()
            assertEquals(120000L, finalTrips.first().remainingMinor)
            assertTrue(finalTrips.first().expenses.isEmpty())
            assertEquals(165000L, finalTrips.last().remainingMinor)
        } finally {
            reopened.close()
            app.deleteDatabase(file)
        }
    }

    @Test fun tripChangesPreserveHistoryAndEmptyState() = runBlocking {
        val app = RuntimeEnvironment.getApplication()
        val file = "trip-actions-test.db"
        fun open() = Room.databaseBuilder(app, EstrellaDatabase::class.java, file).build()
        app.deleteDatabase(file)
        val db = open()
        try {
            val dao = db.trips()
            dao.initialize()
            val demo = dao.observe().first().single()
            val id = dao.create(Trip(name = "Paris", dates = "May", budget = 900, currency = "EUR"))
            dao.editTrip(demo.trip.copy(name = "Osaka", dates = "June", currency = "GBP", budget = 1800))
            val edited = dao.observe().first()
            assertEquals(id, edited.single { it.trip.active }.trip.id)
            assertEquals("Osaka", edited.last().trip.name)
            assertEquals("June", edited.last().trip.dates)
            assertEquals("GBP", edited.last().trip.currency)
            assertEquals(145000L, edited.last().remainingMinor)
            assertEquals(demo.expenses, edited.last().expenses)
            assertTrue(runCatching { dao.deleteTrip(demo.trip.id, 0) }.isFailure)
            dao.deleteTrip(id, 0)
            assertTrue(dao.observe().first().single().trip.active)
            val third = dao.create(Trip(name = "London", dates = "", budget = 450, currency = "GBP"))
            dao.deleteTrip(demo.trip.id, 4)
            assertEquals(third, dao.observe().first().single().trip.id)
            db.openHelper.readableDatabase.query("SELECT COUNT(*) FROM expenses").use {
                assertTrue(it.moveToFirst())
                assertEquals(0, it.getInt(0))
            }
            dao.deleteTrip(third, 0)
        } finally { db.close() }
        val reopened = open()
        try {
            val dao = reopened.trips()
            dao.initialize()
            assertTrue(dao.observe().first().isEmpty())
            dao.create(Trip(name = "Rome", dates = "", budget = 500, currency = "EUR"))
            assertTrue(dao.observe().first().single().trip.active)
        } finally {
            reopened.close()
            app.deleteDatabase(file)
        }
    }

    @Test fun upgradeAndEditDetailsWithoutChangingSpending() = runBlocking {
        val app = RuntimeEnvironment.getApplication()
        val file = "expense-details-test.db"
        app.deleteDatabase(file)
        val schema = org.json.JSONObject(java.io.File(
            "schemas/com.example.estrella.data.EstrellaDatabase/1.json").readText())
            .getJSONObject("database").getJSONArray("entities")
        val old = app.openOrCreateDatabase(file, 0, null)
        try {
            for (i in 0 until schema.length()) {
                val entity = schema.getJSONObject(i)
                val table = entity.getString("tableName")
                fun sql(obj: org.json.JSONObject) = obj.getString("createSql").replace("${'$'}{TABLE_NAME}", table)
                old.execSQL(sql(entity))
                val indexes = entity.optJSONArray("indices") ?: continue
                for (j in 0 until indexes.length()) old.execSQL(sql(indexes.getJSONObject(j)))
            }
            old.execSQL("INSERT INTO trips VALUES (1,'Paris','May',500,'EUR',1,0)")
            old.execSQL("INSERT INTO expenses VALUES (1,1,'Lunch','12.90','EUR',1433,123456)")
            old.version = 1
        } finally { old.close() }
        fun open() = Room.databaseBuilder(app, EstrellaDatabase::class.java, file)
            .addMigrations(EstrellaDatabase.MIGRATION_1_2, EstrellaDatabase.MIGRATION_2_3, EstrellaDatabase.MIGRATION_3_4).build()
        val first = open()
        try {
            val dao = first.trips()
            val before = dao.observe().first().single()
            assertEquals("USD", before.trip.budgetCurrency)
            val lunch = before.expenses.single()
            assertEquals(com.example.estrella.domain.BudgetRate("1433", "12.90"), lunch.purchaseRate)
            assertNull(lunch.category)
            assertNull(lunch.description)
            assertEquals(48567L, before.remainingMinor)
            dao.edit(lunch.copy(category = ExpenseCategory.FOOD, description = "  Bistro  "))
            dao.record(Expense(tripId = 1, title = "Train", amount = "1", currency = "EUR", cents = 110,
                category = ExpenseCategory.TRANSPORT, description = "Airport"))
        } finally { first.close() }
        val second = open()
        try {
            val dao = second.trips()
            val after = dao.observe().first().single()
            val lunch = after.expenses.single { it.title == "Lunch" }
            assertEquals(ExpenseCategory.FOOD, lunch.category)
            assertEquals("Bistro", lunch.description)
            assertEquals(123456L, lunch.createdAt)
            assertEquals(ExpenseCategory.TRANSPORT, after.expenses.single { it.title == "Train" }.category)
            dao.edit(lunch.copy(category = null, description = " "))
            val cleared = dao.observe().first().single()
            assertEquals(48457L, cleared.remainingMinor)
            val check = cleared.expenses.single { it.id == 1L }
            assertNull(check.category)
            assertNull(check.description)
        } finally {
            second.close()
            app.deleteDatabase(file)
        }
    }
    @Test fun purchaseQuoteSurvivesEditsAndRestart() = runBlocking {
        val app = RuntimeEnvironment.getApplication()
        val file = "purchase-quote-test.db"
        app.deleteDatabase(file)
        fun open() = Room.databaseBuilder(app, EstrellaDatabase::class.java, file).build()
        val rates = com.example.estrella.domain.Rates("2026-12-21", mapOf(
            "USD" to 1.toBigDecimal(), "JPY" to 150.toBigDecimal(), "EUR" to "0.86667".toBigDecimal()))
        val rate = requireNotNull(com.example.estrella.domain.budgetRate("JPY", "EUR", rates))
        val db = open()
        try {
            val dao = db.trips()
            val id = dao.create(Trip(name = "Kyoto", dates = "", budget = 500,
                currency = "JPY", budgetCurrency = "EUR"))
            dao.record(Expense(tripId = id, title = "Lunch", currency = "JPY", amount = "1200",
                cents = rate.cost(1200.toBigDecimal()), purchaseRate = rate))
            val lunch = dao.observe().first().single().expenses.single()
            assertEquals(693L, lunch.cents)
            assertEquals(6933L, lunch.revisedCents("12000"))
            dao.edit(lunch.copy(amount = "12000", cents = requireNotNull(lunch.revisedCents("12000"))))
        } finally { db.close() }
        val reopened = open()
        try {
            val trip = reopened.trips().observe().first().single()
            assertEquals(43067L, trip.remainingMinor)
            val lunch = trip.expenses.single()
            assertEquals(rate, lunch.purchaseRate)
            assertEquals(693L, lunch.revisedCents("1200"))
            assertEquals(69334L, lunch.revisedCents("120000"))
        } finally {
            reopened.close()
            app.deleteDatabase(file)
        }
    }

    @Test fun savedDefaultsAndBudgetPrecision() {
        val app = RuntimeEnvironment.getApplication()
        CurrencySettings(app).save("JPY", "EUR", false)
        val settings = CurrencySettings(app)
        assertEquals("JPY", settings.home)
        assertEquals("EUR", settings.source)
        assertFalse(settings.remember)
        assertEquals(2000L, tokyo.copy(budgetCurrency = "JPY").budgetMinor)
        assertEquals(2000000L, tokyo.copy(budgetCurrency = "KWD").budgetMinor)
        val rates = com.example.estrella.domain.Rates("2026-12-20",
            mapOf("USD" to 1.toBigDecimal(), "JPY" to 150.toBigDecimal(), "KWD" to "0.307".toBigDecimal()))
        assertEquals(2456L, com.example.estrella.domain.budgetCost(1200.toBigDecimal(), "JPY", "KWD", rates))
        assertEquals(1200L, com.example.estrella.domain.budgetCost(1200.toBigDecimal(), "JPY", "JPY", null))
        assertNull(com.example.estrella.domain.budgetCost(1200.toBigDecimal(), "JPY", "EUR", rates))
    }
}
