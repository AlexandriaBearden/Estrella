package com.example.estrella.data

import android.content.Context
import com.example.estrella.domain.currencies

class CurrencySettings(context: Context) {
    private val prefs = context.getSharedPreferences("exchange", Context.MODE_PRIVATE)
    val home get() = prefs.getString("home", null)?.takeIf { it in currencies } ?: "USD"
    val remember get() = prefs.getBoolean("rememberPair", true)
    val source get() = prefs.getString("source", null)?.takeIf { it in currencies }
        ?: if (home == "JPY") "USD" else "JPY"

    fun save(home: String, source: String, remember: Boolean) {
        require(home in currencies && source in currencies && source != home)
        prefs.edit().putString("home", home).putString("source", source)
            .putBoolean("rememberPair", remember).putString("from", source).putString("to", home).apply()
    }
}
