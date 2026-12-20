package com.example.estrella.ui.converter

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.estrella.data.CurrencySettings
import com.example.estrella.domain.currencies
import com.example.estrella.domain.currencyName
import com.example.estrella.ui.dashboard.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SettingsSheet(settings: CurrencySettings, close: () -> Unit,
                           save: (String, String, Boolean) -> Unit) {
    var home by rememberSaveable { mutableStateOf(settings.home) }
    var source by rememberSaveable { mutableStateOf(settings.source) }
    var rememberLast by rememberSaveable { mutableStateOf(settings.remember) }
    var picker by rememberSaveable { mutableStateOf("") }
    ModalBottomSheet(onDismissRequest = close, containerColor = Paper,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Settings", fontFamily = FontFamily.Serif, fontSize = 30.sp, color = Ink)
            Text("Home currency", color = Ink)
            CurrencyButton(home) { picker = "home" }
            Text("Used for new trip budgets and as the default conversion result. Existing trips keep their currency.",
                color = Muted, fontSize = 14.sp)
            HorizontalDivider(color = Sage)
            Text("Convert from", color = Ink)
            CurrencyButton(source) { picker = "source" }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Remember last currency pair", Modifier.weight(1f), color = Ink)
                Switch(checked = rememberLast, onCheckedChange = { rememberLast = it })
            }
            Text(if (rememberLast) "After setup, reopen with the last pair you used."
                else "Open Convert with $source → $home each time.", color = Muted, fontSize = 14.sp)
            if (home == source) Text("Choose two different currencies.", color = MaterialTheme.colorScheme.error)
            Button({ save(home, source, rememberLast) }, Modifier.fillMaxWidth().heightIn(min = 50.dp), enabled = home != source) {
                Text("Save settings")
            }
            TextButton(close, Modifier.align(Alignment.CenterHorizontally)) { Text("Cancel") }
        }
        if (picker.isNotEmpty()) CurrencyPicker(if (picker == "home") home else source, { picker = "" }) {
            if (picker == "home") {
                if (source == it) source = home
                home = it
            } else {
                source = it
            }
        }
    }
}

@Composable
private fun CurrencyButton(code: String, click: () -> Unit) {
    OutlinedButton(click, Modifier.fillMaxWidth().heightIn(min = 50.dp)) {
        Text("${currencies[code]}  $code  ·  ${currencyName(code)}", Modifier.weight(1f))
        Text("›", fontSize = 22.sp)
    }
}
