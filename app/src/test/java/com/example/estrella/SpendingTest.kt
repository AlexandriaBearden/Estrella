package com.example.estrella

import com.example.estrella.data.*
import com.example.estrella.ui.dashboard.breakdown
import org.junit.Assert.*
import org.junit.Test

class SpendingTest {
    @Test fun mixedCurrenciesUseRecordedCents() {
        val rows = sampleExpenses(1) + Expense(tripId = 1, title = "Lunch", amount = "12",
            currency = "EUR", cents = 1300, category = ExpenseCategory.FOOD)
        val result = breakdown(rows)
        assertEquals("Lodging", result.first().label)
        assertEquals(36300L, result.sumOf { it.cents })
        assertEquals(2100L, result.single { it.label == "Food & drink" }.cents)
        assertEquals(1.0, result.sumOf { it.share }, 0.00001)
    }

    @Test fun uncategorizedStaysSeparateFromOther() {
        val old = sampleExpenses(1).first().copy(category = null)
        val groups = breakdown(listOf(old, old.copy(category = ExpenseCategory.OTHER)))
        assertEquals(setOf("Uncategorized", "Other"), groups.map { it.label }.toSet())
        assertEquals(0.5, groups.first().share, 0.0)
    }

    @Test fun emptyAndZeroSpending() {
        assertTrue(breakdown(emptyList()).isEmpty())
        assertEquals(0.0, breakdown(listOf(sampleExpenses(1).first().copy(cents = 0))).single().share, 0.0)
    }
}
