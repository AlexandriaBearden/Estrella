package com.example.estrella

import com.example.estrella.domain.Rates
import com.example.estrella.domain.budgetCost
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.math.BigDecimal

class BudgetCostTest {
    private val rates = Rates("2026-01-01", mapOf(
        "USD" to BigDecimal.ONE, "JPY" to BigDecimal("150"), "EUR" to BigDecimal("0.90")
    ))

    @Test fun unavailableQuotesNeverBecomeFreeExpenses() {
        assertNull(budgetCost(BigDecimal.ONE, "JPY", "EUR", null))
        assertNull(budgetCost(BigDecimal.ONE, "GBP", "EUR", rates))
        assertNull(budgetCost(BigDecimal.ONE, "JPY", "GBP", rates))
    }

    @Test fun sameCurrencyWorksOffline() {
        assertEquals(1250L, budgetCost(BigDecimal("12.50"), "EUR", "EUR", null))
    }

    @Test fun roundOnlyOnceInTheTripCurrency() {
        assertEquals(1L, budgetCost(BigDecimal.ONE, "JPY", "EUR", rates))
        assertEquals(2L, budgetCost(BigDecimal("0.01"), "USD", "JPY", rates))
    }
}
