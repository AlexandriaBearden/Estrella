package com.example.estrella

import com.example.estrella.data.*
import com.example.estrella.domain.*
import com.example.estrella.ui.dashboard.revisedCents
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import kotlinx.coroutines.runBlocking
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], manifest = Config.NONE)
class RateTest {
    private val body = """[
        {"date":"2026-12-15","base":"USD","quote":"JPY","rate":150.0},
        {"date":"2026-12-18","base":"USD","quote":"EUR","rate":0.9}
    ]"""

    @Test fun v2CrossRateUsesOlderDate() {
        val rates = parseRates(body)
        assertEquals("7.20", rates.convert(1200.toBigDecimal(), "JPY", "EUR").toPlainString())
        assertFalse(rates.isStale("EUR", "USD", LocalDate.parse("2026-12-20")))
        assertTrue(rates.isStale("EUR", "JPY", LocalDate.parse("2026-12-20")))
        assertFalse("CAD" in rates.perDollar)
    }

    @Test fun rejectsInvalidResponses() {
        listOf("[]", "bad data", body.replace("USD", "JPY"), body.replace("150.0", "-1")).forEach {
            assertTrue(runCatching { parseRates(it) }.isFailure)
        }
    }

    @Test fun cachedRatesAndPairSurviveUpgrade() = runBlocking {
        val app = RuntimeEnvironment.getApplication()
        val prefs = app.getSharedPreferences("exchange", 0)
        prefs.edit().putString("rates", """{"base":"USD","date":"2026-12-17","rates":{"JPY":150}}""").apply()
        val repo = ExchangeRateRepository(app)
        assertEquals(800L, repo.cached()!!.cents(1200.toBigDecimal(), "JPY"))
        repo.rememberPair("EUR","KWD")
        prefs.edit().putString("v2", body).apply()
        val reopened = ExchangeRateRepository(app)
        assertEquals("EUR", reopened.preferredFrom)
        assertEquals("KWD", reopened.preferredTo)
        assertTrue("EUR" in reopened.cached()!!.perDollar)
    }

    @Test fun searchesAndPrecision() {
        assertEquals(67, currencies.size)
        assertEquals("JPY", searchCurrencies(" jPy ").first())
        assertTrue("THB" in searchCurrencies("Thailand"))
        assertTrue("EUR" in searchCurrencies("France"))
        assertTrue("INR" in searchCurrencies("rupee"))
        assertTrue(searchCurrencies("nonsense").isEmpty())
        assertEquals("1.234", keyInput("1.23", "4", "KWD"))
        assertEquals(400L, Expense(tripId = 1, title = "Taxi", amount = "1.234", currency = "KWD",
            cents = 400).revisedCents("1.234"))
    }
}
