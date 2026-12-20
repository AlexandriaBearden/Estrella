package com.example.estrella.ui.dashboard

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.estrella.data.Expense
import com.example.estrella.data.ExpenseCategory
import com.example.estrella.viewmodel.TripViewModel
import com.example.estrella.domain.digits
import com.example.estrella.domain.money
import java.math.RoundingMode

internal fun Expense.revisedCents(raw: String): Long? {
    val value = raw.replace(',', '.')
    if (!value.matches(Regex("[0-9]{1,8}(?:[.][0-9]{1,3})?"))) return null
    val local = value.toBigDecimal()
    if (local.signum() <= 0 || local.scale() > digits(currency)) return null
    // Existing rows have both recorded amounts but no separate historical FX quote.
    return runCatching {
        local.multiply(cents.toBigDecimal()).divide(amount.toBigDecimal(), 0, RoundingMode.HALF_UP)
            .longValueExact()
    }.getOrNull()?.takeIf { it > 0 }
}

@Composable
internal fun ExpenseEditor(item: Expense, model: TripViewModel?, budgetCurrency: String, dismiss: () -> Unit) {
    var title by rememberSaveable(item.id) { mutableStateOf(item.title) }
    var amount by rememberSaveable(item.id) { mutableStateOf(item.amount) }
    var category by rememberSaveable(item.id) { mutableStateOf(item.category) }
    var description by rememberSaveable(item.id) { mutableStateOf(item.description.orEmpty()) }
    var removing by rememberSaveable(item.id) { mutableStateOf(false) }
    val cents = item.revisedCents(amount)
    if (removing) {
        AlertDialog(onDismissRequest = { removing = false },
            title = { Text("Delete expense?", fontFamily = FontFamily.Serif) },
            text = { Text("Remove “" + item.title + "” and return " + money(item.cents, budgetCurrency) + " to this trip’s budget?") },
            confirmButton = {
                TextButton({ model?.save({ remove(item) }, dismiss) }) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton({ removing = false }) { Text("Cancel") } })
        return
    }
    AlertDialog(onDismissRequest = dismiss,
        title = { Text("Edit expense", fontFamily = FontFamily.Serif) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(title, { title = it.take(60) }, label = { Text("Name") },
                    singleLine = true, isError = title.isBlank())
                OutlinedTextField(amount, { amount = it.take(12) }, label = { Text("Amount (" + item.currency + ")") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true, isError = cents == null)
                Text(if (cents == null) "Enter a positive amount in " + item.currency
                    else money(cents, budgetCurrency) + " · Based on the original purchase", color = Muted)
                ExpenseFields(category, description, { category = it }, { description = it })
                TextButton({ removing = true }) { Text("Delete expense", color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            Button({
                if (cents != null) model?.save({
                    edit(item.copy(title = title.trim(), amount = amount.replace(',', '.'), cents = cents,
                        category = category, description = description.trim().ifEmpty { null }))
                }, dismiss)
            }, enabled = title.isNotBlank() && cents != null) { Text("Save") }
        },
        dismissButton = { TextButton(dismiss) { Text("Cancel") } })
}

@Composable
internal fun ExpenseFields(
    category: ExpenseCategory?, description: String,
    choose: (ExpenseCategory?) -> Unit, describe: (String) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        OutlinedButton({ expanded = true }, Modifier.fillMaxWidth()) {
            Text((category?.label ?: "Category (optional)") + "  ▾")
        }
        DropdownMenu(expanded, { expanded = false }, Modifier.heightIn(max = 320.dp)) {
            DropdownMenuItem(text = { Text("Uncategorized") },
                onClick = { choose(null); expanded = false })
            ExpenseCategory.entries.forEach { option ->
                DropdownMenuItem(text = { Text(option.label) },
                    onClick = { choose(option); expanded = false })
            }
        }
    }
    OutlinedTextField(description, { if (it.length <= 240) describe(it) },
        modifier = Modifier.fillMaxWidth(), label = { Text("Description (optional)") },
        supportingText = { Text("${description.length}/240") }, maxLines = 3)
}

@Composable
internal fun ExpenseDetailsDialog(
    initialCategory: ExpenseCategory?, initialDescription: String,
    dismiss: () -> Unit, apply: (ExpenseCategory?, String) -> Unit
) {
    var category by rememberSaveable { mutableStateOf(initialCategory) }
    var description by rememberSaveable { mutableStateOf(initialDescription) }
    AlertDialog(onDismissRequest = dismiss,
        title = { Text("Expense details", fontFamily = FontFamily.Serif) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                ExpenseFields(category, description, { category = it }, { description = it })
            }
        },
        confirmButton = { Button({ apply(category, description.trim()) }) { Text("Done") } },
        dismissButton = { TextButton(dismiss) { Text("Cancel") } })
}
