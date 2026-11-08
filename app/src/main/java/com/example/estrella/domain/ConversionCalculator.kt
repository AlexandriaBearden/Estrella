package com.example.estrella.domain

object ConversionCalculator {

    fun convert(
        amount: Double,
        rate: Double,
        reverse: Boolean = false
    ): Double {

        require(rate > 0) {
            "Exchange rate must be greater than zero."
        }

        return if (reverse) {
            amount / rate
        } else {
            amount * rate
        }
    }
}