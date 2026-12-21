package com.example.estrella.domain

import java.math.BigDecimal
import java.math.RoundingMode.HALF_UP
import java.util.Currency
import java.util.Locale

import java.time.LocalDate

private val codes = "USD JPY EUR GBP CAD AUD SEK CHF MXN KRW AED ARS BHD BRL CLP CNY COP CRC CZK DKK DOP EGP HKD HUF IDR ILS INR ISK JOD KES KWD MAD MYR NOK NZD PEN PHP PLN QAR RON SAR SGD THB TRY TWD UAH VND ZAR OMR BDT PKR LKR NPR FJD JMD TND RSD GEL HNL PYG UYU GTQ BOB KHR TZS XOF XAF".split(" ")
private fun region(code: String) = when (code) {
    "XAF", "XOF" -> ""
    else -> code.take(2)
}

val currencies = codes.associateWith { code ->
    region(code).map { String(Character.toChars(0x1F1E6 + (it - 'A'))) }.joinToString("").ifEmpty { "🌍" }
}
fun currencyName(code: String) = Currency.getInstance(code).getDisplayName(Locale.US)
private val index by lazy {
    codes.associateWith { code ->
        val country = Locale("", region(code)).getDisplayCountry(Locale.US)
        val extra = when (code) {
            "EUR" -> "Europe Germany France Italy Spain Portugal Netherlands Greece Austria Ireland Belgium Finland Croatia Cyprus Malta Luxembourg Slovakia Slovenia Estonia Latvia Lithuania Bulgaria"
            "GBP" -> "UK Britain England Scotland Wales"
            "USD" -> "USA America"
            "AED" -> "Dubai UAE"
            "XAF" -> "Central Africa Cameroon Chad Gabon Congo Equatorial Guinea"
            "XOF" -> "West Africa Senegal Benin Burkina Faso Ivory Coast Mali Niger Togo Guinea-Bissau"
            else -> ""
        }
        "$code ${currencyName(code)} $country $extra".lowercase(Locale.ROOT)
    }
}
fun searchCurrencies(query: String): List<String> {
    val term = query.trim().lowercase(Locale.ROOT)
    return codes.filter { term in index.getValue(it) }
        .sortedByDescending { it.equals(term, ignoreCase = true) }
}
fun digits(code: String) = Currency.getInstance(code).defaultFractionDigits
fun formatted(amount: BigDecimal, code: String) =
    String.format(Locale.US, "%,.${digits(code)}f", amount)

data class Rates(val date: String, val perDollar: Map<String, BigDecimal>,
                 val dates: Map<String, LocalDate> = emptyMap(), val cachedCodes: Set<String> = emptySet()) {
    fun quotedOn(from: String, to: String): LocalDate =
        listOfNotNull(dates[from], dates[to]).minOrNull() ?: LocalDate.parse(date)

    fun isStale(from: String, to: String, today: LocalDate) =
        quotedOn(from, to).isBefore(today.minusDays(3))

    init {
        require(perDollar["USD"] == BigDecimal.ONE)
        require(perDollar.values.all { it.signum() > 0 })
    }

    fun convert(amount: BigDecimal, from: String, to: String, scale: Int = digits(to)) =
        amount.multiply(perDollar.getValue(to)).divide(perDollar.getValue(from), scale, HALF_UP)

    fun cents(amount: BigDecimal, from: String) =
        convert(amount, from, "USD").movePointRight(2).longValueExact()
}

fun keyInput(old: String, key: String, currency: String): String {
    if (key == "⌫") return old.dropLast(1)
    if (key == ".") return if (digits(currency) == 0 || '.' in old) old else old.ifEmpty { "0" } + "."
    if ('.' in old && old.substringAfter('.').length >= digits(currency)) return old
    if ('.' !in old && old.length >= 8) return old
    return if (old == "0") key else old + key
}

// Store a ratio, not a rounded cross rate. The numerator is in budget minor units.
data class BudgetRate(val minorNumerator: String, val localDenominator: String) {
    fun cost(amount: BigDecimal): Long = amount.multiply(minorNumerator.toBigDecimal())
        .divide(localDenominator.toBigDecimal(), 0, HALF_UP).longValueExact()
}

fun budgetRate(from: String, budget: String, rates: Rates?): BudgetRate? {
    val scale = digits(budget)
    if (from == budget) return BudgetRate(BigDecimal.ONE.movePointRight(scale).toPlainString(), "1")
    val quotes = rates?.perDollar ?: return null
    val target = quotes[budget] ?: return null
    val source = quotes[from] ?: return null
    return BudgetRate(target.movePointRight(scale).toPlainString(), source.toPlainString())
}

fun budgetCost(amount: BigDecimal, from: String, budget: String, rates: Rates?): Long? =
    budgetRate(from, budget, rates)?.cost(amount)

fun money(minor: Long, code: String): String {
    val value = BigDecimal.valueOf(minor, digits(code))
    return formatted(value, code) + " " + code
}
