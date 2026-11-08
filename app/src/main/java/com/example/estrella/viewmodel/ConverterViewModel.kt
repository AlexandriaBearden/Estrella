package com.example.estrella.viewmodel

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel

import com.example.estrella.domain.ConversionCalculator

// handles amount, currency direction and conversion results

class ConverterViewModel : ViewModel() {

    var amount by mutableStateOf("100")
        private set

    var isUsdToSek by mutableStateOf(true)
        private set

    // example rate until API implementation

    private val sampleRate = 9.50

    val toCurrency: String
        get() = if (isUsdToSek) "SEK" else "USD"

    val convertedAmount: Double
        get() {
            val input = amount.toDoubleOrNull() ?: 0.0

            return ConversionCalculator.convert(
                amount = input,
                rate = sampleRate,
                reverse = !isUsdToSek
            )
        }

    fun updateAmount(newAmount: String) {
        amount = newAmount
    }

    fun swapCurrencies() {
        isUsdToSek = !isUsdToSek
    }
}