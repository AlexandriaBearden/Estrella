package com.example.estrella.data

import android.content.Context
import com.example.estrella.domain.Rates
import com.example.estrella.domain.currencies
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.math.BigDecimal
import java.net.URL
import java.time.LocalDate
import javax.net.ssl.HttpsURLConnection

internal fun parseRates(body: String): Rates {
    val rows = JSONArray(body)
    val values = mutableMapOf("USD" to BigDecimal.ONE)
    val dates = mutableMapOf<String, LocalDate>()
    for (i in 0 until rows.length()) {
        val row = rows.getJSONObject(i)
        val code = row.getString("quote")
        if (code == "USD" || code !in currencies) continue
        require(row.getString("base") == "USD")
        val date = LocalDate.parse(row.getString("date"))
        if (dates[code]?.isAfter(date) == true) continue
        val rate = row.getString("rate").toBigDecimal()
        require(rate >= BigDecimal("0.0001") && rate <= BigDecimal("10000000"))
        dates[code] = date
        values[code] = rate
    }
    require(dates.isNotEmpty())
    return Rates(dates.values.min().toString(), values, dates)
}

// Read older installations without requiring a connection on upgrade.
internal fun legacyRates(body: String): Rates {
    val json = JSONObject(body)
    require(json.getString("base") == "USD")
    val table = json.getJSONObject("rates")
    val rows = JSONArray()
    currencies.keys.filter { table.has(it) }.forEach { code ->
        rows.put(JSONObject().put("base", "USD").put("quote", code)
            .put("rate", table.getString(code)).put("date", json.getString("date")))
    }
    return parseRates(rows.toString())
}

class ExchangeRateRepository(context: Context) {
    private val prefs = context.getSharedPreferences("exchange", Context.MODE_PRIVATE)
    val preferredFrom get() = prefs.getString("from", null)?.takeIf { it in currencies } ?: "JPY"
    val preferredTo get() = prefs.getString("to", null)?.takeIf { it in currencies } ?: "USD"
    fun rememberPair(from: String, to: String) {
        prefs.edit().putString("from", from).putString("to", to).apply()
    }

    suspend fun cached(): Rates? = withContext(Dispatchers.IO) {
        runCatching { parseRates(prefs.getString("v2", null).orEmpty()) }.getOrNull()
            ?: runCatching { legacyRates(prefs.getString("rates", null).orEmpty()) }.getOrNull()
    }

    suspend fun fetch(): Rates = withContext(Dispatchers.IO) {
        val quotes = currencies.keys.filterNot { it == "USD" }.joinToString(",")
        val url = URL("https://api.frankfurter.dev/v2/rates?base=USD&quotes=$quotes")
        val connection = url.openConnection() as HttpsURLConnection
        val body = try {
            connection.connectTimeout = 6000
            connection.readTimeout = 6000
            connection.inputStream.bufferedReader().use { it.readText() }
        } finally { connection.disconnect() }
        val fresh = parseRates(body)
        val previous = cached()
        val rows = JSONArray(body)
        // Keep dated quotes if the provider omits a currency on this refresh.
        previous?.dates?.forEach { (code, date) ->
            if (fresh.dates[code]?.let { it >= date } != true) {
                rows.put(JSONObject().put("base", "USD").put("quote", code)
                    .put("rate", previous.perDollar.getValue(code).toPlainString()).put("date", date.toString()))
            }
        }
        val combined = parseRates(rows.toString())
        prefs.edit().putString("v2", rows.toString()).remove("rates").apply()
        combined.copy(cachedCodes = combined.dates.keys.filter { fresh.dates[it] != combined.dates[it] }.toSet())
    }
}
