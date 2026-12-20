package com.example.estrella.ui.converter

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.estrella.domain.*
import com.example.estrella.ui.dashboard.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CurrencyPicker(current: String, close: () -> Unit, select: (String) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    val results = remember(query) { searchCurrencies(query) }
    ModalBottomSheet(onDismissRequest = close, containerColor = Paper,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().fillMaxHeight(.86f).padding(horizontal = 20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Select currency", Modifier.weight(1f), fontFamily = FontFamily.Serif, fontSize = 25.sp)
                IconButton(close) { Icon(Icons.Outlined.Close, "Close currency list") }
            }
            OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth().padding(vertical = 10.dp),
                placeholder = { Text("Code, currency or country") },
                leadingIcon = { Icon(Icons.Outlined.Search, null) },
                trailingIcon = {
                    if (query.isNotEmpty()) IconButton({ query = "" }) {
                        Icon(Icons.Outlined.Close, "Clear search")
                    }
                }, singleLine = true)
            if (results.isEmpty()) Text("No match. Try a code like JPY.", color = Muted)
            key(query) {
                LazyColumn(Modifier.weight(1f)) {
                    items(results, key = { it }) { code ->
                        Row(Modifier.fillMaxWidth().clickable { select(code); close() }
                            .heightIn(min = 58.dp).padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Text(currencies.getValue(code), fontSize = 21.sp)
                            Text(code, Modifier.padding(horizontal = 12.dp), fontWeight = FontWeight.SemiBold)
                            Text(currencyName(code), Modifier.weight(1f), color = Muted)
                            if (code == current) Icon(Icons.Outlined.Check, "Selected", tint = Pine)
                        }
                        HorizontalDivider(color = Sage)
                    }
                }
            }
        }
    }
}
