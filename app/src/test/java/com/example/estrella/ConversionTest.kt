package com.example.estrella

import com.example.estrella.domain.*
import org.junit.Assert.assertEquals
import org.junit.Test

class ConversionTest {
    private val rates = Rates("sample", mapOf("JPY" to 150.toBigDecimal(),
        "USD" to 1.toBigDecimal(), "EUR" to "0.90".toBigDecimal()))

    @Test fun yenPurchase() = assertEquals(800L, rates.cents(1200.toBigDecimal(), "JPY"))
    @Test fun crossRate() = assertEquals("7.20", rates.convert(1200.toBigDecimal(), "JPY", "EUR").toPlainString())
    @Test fun roundsHalfUp() = assertEquals("2", rates.convert("0.01".toBigDecimal(), "USD", "JPY").toPlainString())
    @Test fun noFractionalYen() = assertEquals("1", keyInput("1", ".", "JPY"))
    @Test fun decimalLimit() = assertEquals("1.23", keyInput("1.23", "4", "USD"))
    @Test fun backspace() = assertEquals("1.", keyInput("1.2", "⌫", "USD"))
    @Test(expected = IllegalArgumentException::class) fun rejectsZero() {
        Rates("", mapOf("USD" to 1.toBigDecimal(), "JPY" to 0.toBigDecimal()))
    }
}
