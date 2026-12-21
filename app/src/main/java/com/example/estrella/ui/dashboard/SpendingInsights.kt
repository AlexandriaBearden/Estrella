package com.example.estrella.ui.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.estrella.data.*
import com.example.estrella.domain.money
import java.util.Locale

internal data class SpendingGroup(val label: String, val expenses: List<Expense>, val total: Long) {
    val cents = expenses.sumOf { it.cents }
    val share = if (total > 0) cents.toDouble() / total else 0.0
}

internal fun breakdown(entries: List<Expense>): List<SpendingGroup> {
    val total = entries.sumOf { it.cents }
    return entries.groupBy { it.category }.map { (category, rows) ->
        SpendingGroup(category?.label ?: "Uncategorized", rows.sortedByDescending { it.id }, total)
    }.sortedByDescending { it.cents }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SpendingInsights(history: TripHistory, close: () -> Unit, edit: (Long) -> Unit) {
    val groups = remember(history) { breakdown(history.expenses) }
    var expanded by rememberSaveable(history.trip.id) { mutableStateOf<String?>(null) }
    val code = history.trip.budgetCurrency
    val balance = history.remainingMinor
    val total = history.trip.budgetMinor - balance
    ModalBottomSheet(onDismissRequest = close, containerColor = Paper,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        LazyColumn(Modifier.fillMaxWidth().padding(horizontal = 20.dp),
            contentPadding = PaddingValues(bottom = 30.dp)) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Spending insights", Modifier.weight(1f), fontFamily = FontFamily.Serif,
                        fontSize = 25.sp, color = Ink)
                    TextButton(close) { Text("Done") }
                }
                Column(Modifier.fillMaxWidth().padding(vertical = 12.dp)
                    .background(Sage, RoundedCornerShape(18.dp)).padding(18.dp)) {
                    Text(history.trip.name + " · Total spent", color = Muted)
                    Text(money(total, code), fontSize = 32.sp, fontFamily = FontFamily.Serif, color = Ink)
                    Text(if (balance < 0) money(-balance, code) + " over budget"
                        else money(balance, code) + " remaining", color = Pine)
                }
                if (groups.isEmpty()) EmptyState("No spending yet", "Add an expense to see your spending by category.")
                else {
                    Text("Share of spending", fontWeight = FontWeight.SemiBold, color = Ink)
                    Text("Tap a category to see its expenses.", color = Muted, fontSize = 14.sp)
                }
            }
            groups.forEach { group ->
                val open = expanded == group.label
                item(key = group.label) {
                    Column(Modifier.fillMaxWidth().clickable {
                        expanded = if (open) null else group.label
                    }.padding(vertical = 14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(group.label, Modifier.weight(1f), color = Ink)
                            Text(money(group.cents, code), fontWeight = FontWeight.SemiBold, color = Pine)
                            Text(if (open) "  −" else "  +", color = Pine)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            LinearProgressIndicator(progress = { group.share.toFloat() },
                                modifier = Modifier.weight(1f).height(7.dp), color = Pine, trackColor = Sage)
                            Text(String.format(Locale.US, "   %.1f%%", group.share * 100),
                                fontSize = 14.sp, color = Muted)
                        }
                    }
                }
                if (open) items(group.expenses, key = { it.id }) { row ->
                    Transaction(row, code) { edit(row.id) }
                }
            }
        }
    }
}
