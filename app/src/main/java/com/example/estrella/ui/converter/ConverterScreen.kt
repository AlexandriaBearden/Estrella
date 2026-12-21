package com.example.estrella.ui.converter

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.estrella.R
import com.example.estrella.data.ExpenseCategory
import com.example.estrella.domain.*
import com.example.estrella.ui.dashboard.*
import com.example.estrella.viewmodel.ConverterViewModel
import java.math.BigDecimal

@Composable
fun ConverterScreen(
    model: ConverterViewModel, modifier: Modifier, expense: Boolean, remaining: Long?, tripName: String?,
    budgetCurrency: String, tripCurrency: String, onClose: () -> Unit, onSave: (String, String, Long, BudgetRate, ExpenseCategory?, String?) -> Unit
) {
    var from by rememberSaveable { mutableStateOf(if (expense) tripCurrency else model.preferredFrom) }
    var to by rememberSaveable { mutableStateOf(if (expense) budgetCurrency else model.preferredTo) }
    var input by rememberSaveable { mutableStateOf("") }
    LaunchedEffect(from, to) { if (!expense) model.rememberPair(from, to) }
    var category by rememberSaveable { mutableStateOf<ExpenseCategory?>(null) }
    var description by rememberSaveable { mutableStateOf("") }
    var showDetails by rememberSaveable { mutableStateOf(false) }
    val amount = input.toBigDecimalOrNull() ?: BigDecimal.ZERO
    val rates = model.rates
    val target = if (expense) budgetCurrency else to
    val available = rates?.takeIf { from in it.perDollar && target in it.perDollar }
    val purchaseRate = budgetRate(from, budgetCurrency, rates)
    val cost = purchaseRate?.cost(amount)
    var settingsOpen by rememberSaveable { mutableStateOf(false) }
    if (settingsOpen) SettingsSheet(model.settings, { settingsOpen = false }) { home, source, rememberLast ->
        model.settings.save(home, source, rememberLast)
        if (from != source) input = ""
        from = source
        to = home
        settingsOpen = false
    }
    val result = available?.convert(amount, from, target)
    val shape = RoundedCornerShape(14.dp)
    Column(modifier.padding(horizontal = 18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
            if (!expense) IconButton({ settingsOpen = true }, Modifier.align(Alignment.CenterEnd)) {
                Icon(Icons.Outlined.Settings, "Settings", tint = Pine)
            }
            if (expense) IconButton(onClose, Modifier.align(Alignment.CenterStart)) {
                Icon(Icons.Outlined.Close, "Back to trip")
            }
            Row(Modifier.align(Alignment.Center), verticalAlignment = Alignment.CenterVertically) {
                Image(painterResource(R.drawable.estrella_star), null, Modifier.size(34.dp))
                Text(" estrella.", fontSize = 27.sp, fontFamily = FontFamily.Serif)
            }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(if (expense) "Add expense" else "Convert",
                Modifier.padding(vertical = 10.dp), color = Ink, fontFamily = FontFamily.Serif, fontSize = 32.sp)
            if (!expense) {
                Spacer(Modifier.width(12.dp))
                Image(painterResource(R.drawable.olive_sprig), null,
                    Modifier.weight(1f).height(48.dp).offset(x = 18.dp),
                    alignment = Alignment.CenterEnd)
            }
        }
        CurrencyRow(from, input.ifEmpty { "0" }) {
            if (it != from) {
                if (!expense && it == to) to = from
                from = it
                input = ""
            }
        }
        if (!expense) {
            FilledIconButton({
                val old = from
                from = to
                to = old
                input = ""
            }) { Icon(painterResource(R.drawable.ic_swap), "Swap currencies") }
            CurrencyRow(to, result?.let { formatted(it, to) } ?: "—") {
                if (it == from) { from = to; input = "" }
                to = it
            }
        } else {
            Text(cost?.let { money(it, budgetCurrency) } ?: "—",
                Modifier.padding(vertical = 12.dp), fontSize = 24.sp)
        }
        val today = java.time.LocalDate.now()
        val stale = available?.isStale(from, target, today) == true
        val cached = model.refreshFailed || available?.cachedCodes?.any { it == from || it == target } == true
        val date = available?.quotedOn(from, target)
        val availability = when {
            expense && from == budgetCurrency -> "$budgetCurrency budget · No conversion needed"
            model.loading -> if (date == null) "Refreshing rates…" else "Refreshing · $date"
            available == null -> "Rate unavailable for $from / $target · Retry"
            stale && cached -> "Older cached rate · $date · Retry"
            stale -> "Older rate · $date · Refresh"
            cached -> "Cached rate · $date · Retry"
            else -> "Frankfurter · $date · Refresh"
        }
        Column(Modifier.clickable(enabled = !model.loading && !(expense && from == budgetCurrency)) {
            model.refresh()
        }.heightIn(min = 54.dp).padding(vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            if (available != null && !expense) {
                val rate = available.convert(BigDecimal.ONE, from, to, 8).stripTrailingZeros()
                Text("1 $from = ${rate.toPlainString()} $to", color = Pine)
            }
            Text(availability, color = if (stale || cached) androidx.compose.ui.graphics.Color(0xFF88470C) else Muted,
                fontSize = 13.sp)
        }
        if (expense && remaining != null) Text(if (cost == null) "Waiting for conversion" else
            "Balance after purchase   " + money(remaining - cost, budgetCurrency),
            Modifier.fillMaxWidth().background(Sage, shape).padding(12.dp), color = Ink)
        Spacer(Modifier.height(10.dp))
        for (row in listOf("123", "456", "789", ".0⌫")) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for (character in row) {
                    val key = character.toString()
                    val enabled = key != "." || digits(from) > 0
                    Button({ input = keyInput(input, key, from) },
                        Modifier.weight(1f).heightIn(min = 52.dp).semantics {
                            if (key == "⌫") contentDescription = "Backspace"
                        }, enabled = enabled, shape = shape,
                        colors = ButtonDefaults.buttonColors(Sage, Ink),
                        contentPadding = PaddingValues(4.dp)) {
                        Text(key, fontSize = 24.sp)
                    }
                }
            }
            Spacer(Modifier.height(5.dp))
        }
        if (tripName != null) {
            TextButton({ showDetails = true }, Modifier.fillMaxWidth()) {
                val summary = listOfNotNull(category?.label, description.takeIf { it.isNotBlank() })
                Text(summary.joinToString(" · ").ifEmpty { "+ Category & description" },
                    maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            }
            if (showDetails) ExpenseDetailsDialog(category, description, { showDetails = false }) { group, note ->
                category = group
                description = note
                showDetails = false
            }
        }
        if (!expense && tripName != null && budgetCurrency != to && amount.signum() > 0) {
            Text(cost?.let { "Trip cost · " + money(it, budgetCurrency) }
                ?: "Trip rate unavailable · $budgetCurrency", color = Muted, fontSize = 14.sp)
        }
        if (tripName != null) Button({
            if (cost != null && cost > 0) {
                onSave(amount.toPlainString(), from, cost, requireNotNull(purchaseRate), category, description.ifBlank { null })
            }
        }, Modifier.fillMaxWidth().padding(vertical = 8.dp).heightIn(min = 54.dp),
            shape = shape, enabled = cost != null && cost > 0) {
            Text(if (expense) "Save to $tripName" else "Add expense to $tripName", fontSize = 16.sp)
        }
    }
}

@Composable
private fun CurrencyRow(code: String, value: String, select: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Surface(shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, Muted.copy(alpha = .4f))) {
        Row(Modifier.fillMaxWidth().heightIn(min = 74.dp).padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Box {
                TextButton({ open = true }, contentPadding = PaddingValues(4.dp)) {
                    Text("${currencies[code]}  $code ▾", fontSize = 16.sp)
                }
                if (open) CurrencyPicker(code, { open = false }, select)
            }
            Spacer(Modifier.weight(1f))
            Text(value, fontFamily = FontFamily.Serif,
                fontSize = when { value.length > 11 -> 17.sp; value.length > 7 -> 23.sp; else -> 34.sp })
        }
    }
}
