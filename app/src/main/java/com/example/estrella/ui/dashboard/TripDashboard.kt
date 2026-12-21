package com.example.estrella.ui.dashboard

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.estrella.R
import com.example.estrella.ui.converter.ConverterScreen
import java.util.Locale
import com.example.estrella.data.*
import com.example.estrella.viewmodel.TripViewModel
import com.example.estrella.ui.converter.CurrencyPicker
import com.example.estrella.domain.formatted
import com.example.estrella.domain.money

internal val Paper = Color(0xFFFDFDFC)
internal val Ink = Color(0xFF19281C)
internal val Pine = Color(0xFF40583D)
internal val Sage = Color(0xFFE5E8DD)
internal val Muted = Color(0xFF596054)
private val Serif = FontFamily.Serif

private enum class Tab(val label: String, val icon: Int) {
    Convert("Convert", R.drawable.ic_swap),
    Trips("Trips", R.drawable.ic_trip),
    Activity("Activity", R.drawable.ic_chart)
}

@Preview(widthDp = 390, heightDp = 844, showBackground = true)
@Preview(widthDp = 320, heightDp = 640, showBackground = true)
@Composable
private fun DashboardPreview() {
    Dashboard(listOf(TripHistory(tokyo, sampleExpenses(0))), null)
}

@Composable
fun TripDashboard(model: TripViewModel = viewModel()) {
    Dashboard(model.trips, model)
    if (model.loaded) model.error?.let { message ->
        AlertDialog(onDismissRequest = { model.error = null }, text = { Text(message) },
            confirmButton = { TextButton({ model.error = null }) { Text("OK") } })
    }
}

@Composable
private fun Dashboard(trips: List<TripHistory>, model: TripViewModel?) {
    val history = trips.firstOrNull()
    var tab by rememberSaveable { mutableStateOf(Tab.Convert) }
    var detail by rememberSaveable { mutableStateOf(false) }
    var dialog by rememberSaveable { mutableStateOf("") }
    var editing by rememberSaveable { mutableStateOf<Long?>(null) }
    val entries = remember(history) { history?.expenses?.sortedByDescending { it.id }.orEmpty() }
    fun navigate(target: Tab) {
        editing = null
        dialog = ""
        detail = false
        tab = target
    }
    fun openTrip() {
        navigate(Tab.Trips)
        detail = true
    }
    BackHandler(tab != Tab.Convert) {
        when {
            dialog == "expense" -> dialog = ""
            detail -> navigate(Tab.Trips)
            else -> navigate(Tab.Convert)
        }
    }
    MaterialTheme(colorScheme = lightColorScheme(
        primary = Pine, secondary = Pine, background = Paper, surface = Paper, onSurface = Ink,
        surfaceContainer = Paper, surfaceContainerHigh = Paper, surfaceContainerHighest = Sage,
        surfaceVariant = Sage, onSurfaceVariant = Muted, outline = Color(0xFF818B7D),
        outlineVariant = Sage, secondaryContainer = Sage, onSecondaryContainer = Pine
    )) {
        Column(Modifier.fillMaxSize().background(Paper).safeDrawingPadding()) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
                val page = Modifier.widthIn(max = 540.dp).fillMaxWidth()
                if (tab == Tab.Convert || (dialog == "expense" && history != null)) {
                    val active = history?.trip
                    ConverterScreen(viewModel(), page.verticalScroll(rememberScrollState()),
                        dialog == "expense", history?.remainingMinor,
                        tripName = active?.let { it.name + if (it.demo) " (sample)" else "" },
                        onClose = { dialog = "" },
                        budgetCurrency = active?.budgetCurrency ?: "USD",
                        tripCurrency = active?.currency ?: "JPY",
                        onSave = { amount, currency, cents, rate, category, description ->
                            if (active != null) model?.save({
                                record(Expense(tripId = active.id, title = "Expense", amount = amount,
                                    currency = currency, cents = cents, purchaseRate = rate,
                                    category = category, description = description))
                            }, ::openTrip)
                        })
                } else if (history == null && model?.loaded == true) {
                    Column(page.align(Alignment.Center).verticalScroll(rememberScrollState()),
                        horizontalAlignment = Alignment.CenterHorizontally) {
                        EmptyState("No trips yet", "Create a trip to set a budget and track your spending.")
                        Button({ dialog = "new" }) { Text("+ New trip") }
                    }
                } else if (history == null) {
                    if (model?.error == null) CircularProgressIndicator(Modifier.align(Alignment.Center))
                    else Button(onClick = model::load, modifier = Modifier.align(Alignment.Center)) {
                        Text("Could not load trips. Retry")
                    }
                } else if (tab == Tab.Trips && !detail) {
                    TripList(trips, model, page, { dialog = "new" }) { selected ->
                        if (selected.active) openTrip()
                        else model?.save({ select(selected.id) }, ::openTrip)
                    }
                } else {
                    val trip = history.trip

                    val remaining = history.remainingMinor
                    if (tab == Tab.Trips) Column(page.verticalScroll(rememberScrollState())) {
                        TextButton({ navigate(Tab.Trips) }) { Text("‹  All trips") }
                        Brand { dialog = "budget" }
                        if (trip.name.equals("Tokyo", true)) Image(painterResource(R.drawable.tokyo_fuji), null,
                            Modifier.fillMaxWidth().aspectRatio(3f))
                        Column(Modifier.padding(horizontal = 18.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(trip.name, modifier = Modifier.weight(1f, fill = false), fontFamily = Serif, fontSize = 34.sp, color = Ink)
                                Spacer(Modifier.width(16.dp))
                                Text(trip.dates, color = Muted)
                            }
                            Spacer(Modifier.height(12.dp))
                            BudgetCard(trip, remaining)
                            Spacer(Modifier.height(14.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                val button = Modifier.weight(1f).heightIn(min = 52.dp)
                                val shape = RoundedCornerShape(13.dp)
                                Button({ navigate(Tab.Convert) }, button, shape = shape,
                                    colors = ButtonDefaults.buttonColors(Sage, Ink),
                                    contentPadding = PaddingValues(6.dp)) {
                                    Icon(painterResource(R.drawable.ic_swap), null, Modifier.size(20.dp))
                                    Text("  Convert", fontSize = 16.sp)
                                }
                                Button({ dialog = "expense" }, button, shape = shape,
                                    contentPadding = PaddingValues(6.dp)) {
                                    Text("+ Add expense", fontSize = 16.sp)
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("Recent activity", Modifier.weight(1f), color = Ink,
                                    fontFamily = Serif, fontSize = 22.sp)
                                TextButton({ navigate(Tab.Activity) }) { Text("See all  ›") }
                            }
                            if (entries.isEmpty()) EmptyState("No expenses yet",
                                "Your first purchase will appear here.")
                            entries.take(3).forEach { Transaction(it, trip.budgetCurrency) { editing = it.id } }
                        }
                    }
                    else LazyColumn(page.padding(horizontal = 18.dp)) {
                        item { Text(trip.name + " activity", Modifier.padding(vertical = 22.dp),
                            fontFamily = Serif, color = Ink, fontSize = 28.sp) }
                        item {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                TextButton({ navigate(Tab.Trips) }) { Text("Switch trip") }
                                FilledTonalButton({ dialog = "insights" },
                                    colors = ButtonDefaults.filledTonalButtonColors(Sage, Pine)) {
                                    Text("Spending insights")
                                }
                            }
                        }
                        if (entries.isEmpty()) item {
                            EmptyState("No expenses yet", "Add a purchase to start tracking this trip.")
                            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                Button({ dialog = "expense" }) { Text("+ Add expense") }
                            }
                        }
                        items(entries) { Transaction(it, trip.budgetCurrency) { editing = it.id } }
                    }

                }
            }
            HorizontalDivider(color = Sage)
            Row(Modifier.fillMaxWidth()) {
                Tab.entries.forEach { target ->
                    val tint = if (target == tab) Pine else Muted
                    Column(Modifier.weight(1f).clickable { navigate(target) }.padding(vertical = 9.dp),
                        horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(painterResource(target.icon), null, tint = tint)
                        Text(target.label, color = tint, fontSize = 13.sp,
                            fontWeight = if (target == tab) FontWeight.Bold else FontWeight.Normal)
                    }
                }
            }
        }
        if (dialog == "new") {
            ManageTrips(null, model, { dialog = "" }, ::openTrip)
        } else if (history != null && dialog == "budget") {
            ManageTrips(history.trip, model, { dialog = "" }, { dialog = "" })
        }
        if (dialog == "insights" && history != null) {
            SpendingInsights(history, { dialog = "" }) { id ->
                dialog = ""
                editing = id
            }
        }
        entries.firstOrNull { it.id == editing }?.let { item ->
            ExpenseEditor(item, model, requireNotNull(history).trip.budgetCurrency) { editing = null }
        }
    }
}

@Composable
private fun Brand(onSettings: () -> Unit) {
    Box(Modifier.fillMaxWidth().padding(horizontal = 8.dp).heightIn(min = 58.dp)) {
        Row(Modifier.align(Alignment.Center), verticalAlignment = Alignment.CenterVertically) {
            Image(painterResource(R.drawable.estrella_star), null, Modifier.size(38.dp))
            Text(" estrella.", fontFamily = Serif, fontSize = 30.sp, color = Ink)
        }
        IconButton(onSettings, Modifier.align(Alignment.CenterEnd)) {
            Icon(Icons.Outlined.Settings, "Manage trips and budget", tint = Pine)
        }
    }
}

@Composable
private fun BudgetCard(trip: Trip, balance: Long) {
    val fraction = balance / trip.budgetMinor.toFloat()
    Column(Modifier.fillMaxWidth().background(Sage, RoundedCornerShape(20.dp)).padding(16.dp)) {
        Text("Remaining budget", color = Ink, fontSize = 17.sp)
        Text(money(balance, trip.budgetCurrency), fontFamily = Serif, fontSize = 36.sp, color = Ink)
        Text("of " + money(trip.budgetMinor, trip.budgetCurrency), color = Muted)
        Spacer(Modifier.height(10.dp))
        LinearProgressIndicator(progress = { fraction.coerceIn(0f, 1f) },
            modifier = Modifier.fillMaxWidth().height(9.dp), color = Pine,
            trackColor = Color(0xFFC9CEC1))
        Text(if (balance < 0) "Over budget" else String.format(Locale.US, "%.1f%%", fraction * 100),
            Modifier.align(Alignment.End), color = Ink, fontSize = 14.sp)
    }
}

@Composable
internal fun Transaction(item: Expense, budgetCurrency: String, edit: () -> Unit) {
    val icon = when (item.category) {
        ExpenseCategory.FOOD, ExpenseCategory.GROCERIES -> R.drawable.ic_meal
        ExpenseCategory.TRANSPORT -> R.drawable.ic_rail
        ExpenseCategory.LODGING -> R.drawable.ic_trip
        ExpenseCategory.SHOPPING -> R.drawable.ic_bag
        ExpenseCategory.ACTIVITIES, ExpenseCategory.HEALTH, ExpenseCategory.FEES, ExpenseCategory.OTHER -> R.drawable.ic_chart
        null -> when (item.title) {
        "Ramen" -> R.drawable.ic_meal
        "Metro" -> R.drawable.ic_rail
        "Hotel" -> R.drawable.ic_trip
        else -> R.drawable.ic_bag
        }
    }
    val display = formatted(item.amount.toBigDecimal(), item.currency) + " " + item.currency
    Row(Modifier.fillMaxWidth().clickable(onClickLabel = "Edit expense", onClick = edit).padding(vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(painterResource(icon), null,
            Modifier.size(42.dp).background(Sage, CircleShape).padding(10.dp), tint = Pine)
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            val heading = if (item.title == "Expense") item.category?.label ?: item.title else item.title
            Text(heading, color = Ink, fontSize = 17.sp)
            val subtitle = listOfNotNull(item.category?.label?.takeIf { it != heading }, item.description)
                .joinToString(" · ")
            if (subtitle.isNotBlank()) Text(subtitle, color = Muted, fontSize = 13.sp, maxLines = 2,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(display, fontWeight = FontWeight.SemiBold, color = Ink)
            Text(money(item.cents, budgetCurrency), color = Muted, fontSize = 14.sp)
        }
        Text("  ›", color = Pine, fontSize = 20.sp)
    }
    HorizontalDivider(color = Sage)
}

@Composable
private fun ManageTrips(current: Trip?, model: TripViewModel?, dismiss: () -> Unit, done: () -> Unit) {
    val creating = current == null
    val context = androidx.compose.ui.platform.LocalContext.current
    val budgetCurrency = current?.budgetCurrency ?: remember { CurrencySettings(context).home }
    var name by rememberSaveable { mutableStateOf(current?.name.orEmpty()) }
    var dates by rememberSaveable { mutableStateOf(current?.dates.orEmpty()) }
    var currency by rememberSaveable { mutableStateOf(current?.currency ?: "JPY") }
    var raw by rememberSaveable(creating) { mutableStateOf(current?.budget?.toString().orEmpty()) }
    var expanded by remember { mutableStateOf(false) }
    val value = raw.toIntOrNull()?.takeIf { it > 0 }
    AlertDialog(onDismissRequest = dismiss,
        title = { Text(if (creating) "New trip" else "Edit trip", fontFamily = Serif) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, { name = it.take(40) }, label = { Text("Trip name") }, singleLine = true)
                OutlinedTextField(dates, { dates = it.take(24) }, label = { Text("Dates (optional)") }, singleLine = true)
                Box {
                    TextButton({ expanded = true }) { Text("Local currency   " + currency + " ▾") }
                    if (expanded) CurrencyPicker(currency, { expanded = false }) { currency = it }
                }
                OutlinedTextField(raw, { if (it.length <= 8 && it.all(Char::isDigit)) raw = it },
                    label = { Text("Budget (whole $budgetCurrency)") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
            }
        },
        confirmButton = {
            Button({
                if (value != null) model?.save({
                    if (current == null) create(Trip(name = name.trim(), dates = dates.trim(),
                        budget = value, currency = currency, budgetCurrency = budgetCurrency))
                    else editTrip(current.copy(name = name.trim(), dates = dates.trim(),
                        budget = value, currency = currency, budgetCurrency = budgetCurrency))
                }, done)
            }, enabled = value != null && name.isNotBlank()) { Text("Save") }
        },
        dismissButton = { TextButton(dismiss) { Text("Cancel") } })
}

@Composable
internal fun EmptyState(title: String, message: String) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Image(painterResource(R.drawable.olive_sprig), null, Modifier.size(114.dp, 48.dp))
        Text(title, Modifier.padding(top = 10.dp, bottom = 5.dp),
            fontFamily = Serif, fontSize = 23.sp, color = Ink)
        Text(message, color = Muted, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
    }
}

@Composable
private fun TripList(trips: List<TripHistory>, model: TripViewModel?, page: Modifier, create: () -> Unit, open: (Trip) -> Unit) {
    LazyColumn(page.padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Row(Modifier.fillMaxWidth().padding(top = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Trips", Modifier.weight(1f), fontFamily = Serif, fontSize = 32.sp)
                Button(onClick = create) { Text("+ New trip") }
            }
        }
        items(trips, key = { it.trip.id }) { history ->
            val trip = history.trip
            Column(Modifier.fillMaxWidth().background(if (trip.active) Sage else Color(0xFFF1F3EF),
                RoundedCornerShape(18.dp)).clickable { open(trip) }.padding(18.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(trip.name, Modifier.weight(1f), fontFamily = Serif, fontSize = 24.sp)
                    if (trip.active) Text("Current", color = Pine, fontWeight = FontWeight.Bold)
                    TripActions(history, model)
                }
                Text(listOf(trip.currency, trip.dates, if (trip.demo) "Sample" else "")
                    .filter { it.isNotBlank() }.joinToString("  ·  "), color = Muted)
                Spacer(Modifier.height(10.dp))
                Text(money(history.remainingMinor, trip.budgetCurrency) + " remaining", color = Ink, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun TripActions(history: TripHistory, model: TripViewModel?) {
    val trip = history.trip
    var action by rememberSaveable(trip.id) { mutableStateOf("") }
    val close = { action = "" }
    Box {
        IconButton({ action = "menu" }) {
            Icon(Icons.Outlined.MoreVert, "Options for " + trip.name, tint = Pine)
        }
        DropdownMenu(expanded = action == "menu", onDismissRequest = close) {
            DropdownMenuItem(text = { Text("Edit trip") }, onClick = { action = "edit" })
            DropdownMenuItem(text = { Text("Delete trip", color = MaterialTheme.colorScheme.error) },
                onClick = { action = "delete" })
        }
    }
    when (action) {
        "edit" -> ManageTrips(trip, model, close, close)
        "delete" -> {
            val count = history.expenses.size
            val expenses = if (count == 1) "1 expense" else "$count expenses"
            AlertDialog(onDismissRequest = close,
                title = { Text("Delete “" + trip.name + "”?", fontFamily = Serif) },
                text = { Text("This permanently deletes the trip, its budget and $expenses. This cannot be undone.") },
                confirmButton = {
                    TextButton({ model?.save({ deleteTrip(trip.id, count) }, close) }) {
                        Text("Delete trip", color = MaterialTheme.colorScheme.error)
                    }
                },
                dismissButton = { TextButton(close) { Text("Cancel") } })
        }
    }
}
