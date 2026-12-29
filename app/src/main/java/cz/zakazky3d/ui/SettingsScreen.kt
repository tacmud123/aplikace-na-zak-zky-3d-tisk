package cz.zakazky3d.ui

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.activity.result.contract.ActivityResultContracts.OpenDocument
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import cz.zakazky3d.*
import java.io.IOException
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(store: Store, data: Data, bottomBar: @Composable () -> Unit) {
    val s = data.settings
    val context = LocalContext.current
    var pendingImport by remember { mutableStateOf<Data?>(null) }
    fun toast(text: String) = Toast.makeText(context, text, Toast.LENGTH_LONG).show()

    val export = rememberLauncherForActivityResult(CreateDocument("application/json")) { uri ->
        if (uri != null) try {
            (context.contentResolver.openOutputStream(uri, "wt") ?: throw IOException())
                .use { it.write(store.export().encodeToByteArray()) }
            toast("Záloha uložena")
        } catch (_: IOException) { toast("Zálohu se nepodařilo uložit") }
    }
    val import = rememberLauncherForActivityResult(OpenDocument()) { uri ->
        if (uri != null) try {
            val text = (context.contentResolver.openInputStream(uri) ?: throw IOException())
                .use { it.readBytes().decodeToString() }
            // Bez klíče "orders" jde o cizí JSON, ten by jinak smazal všechna data
            require("\"orders\"" in text)
            pendingImport = AppJson.decodeFromString<Data>(text)
        } catch (_: IOException) { toast("Soubor se nepodařilo přečíst")
        } catch (_: IllegalArgumentException) { toast("Tento soubor není záloha aplikace") }
    }

    Scaffold(bottomBar = bottomBar) { pad ->
        Column(Modifier.fillMaxSize().padding(pad).consumeWindowInsets(pad).imePadding()
            .verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(28.dp)) {
            Text("Nastavení", style = MaterialTheme.typography.headlineMedium)

            Section("Ceny filamentů", hint = "Nabízejí se v kalkulačce. Uprav je podle toho, za kolik kupuješ.") {
                s.materials.forEach { m ->
                    fun set(new: Material) = store.saveSettings(
                        s.copy(materials = s.materials.map { if (it.id == m.id) new else it }))
                    key(m.id) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            MaterialName(m.name, Modifier.weight(1f)) { set(m.copy(name = it)) }
                            NumField("Cena", m.pricePerKg, { set(m.copy(pricePerKg = it ?: 0.0)) }, Modifier.weight(1.2f),
                                "${s.currency}/kg")
                            IconButton({ store.saveSettings(s.copy(materials = s.materials - m)) }) {
                                Icon(Icons.Rounded.DeleteOutline, "Odebrat ${m.name}")
                            }
                        }
                    }
                }
                TextButton({ store.saveSettings(s.copy(materials = s.materials + Material(name = "", pricePerKg = 0.0))) }) {
                    Icon(Icons.Rounded.Add, null)
                    Spacer(Modifier.width(8.dp))
                    Text("Přidat materiál")
                }
            }

            Section("Výchozí sazby", hint = "Použijí se v nových výpočtech, uložené zakázky se nezmění.") {
                RateFields(Rates(s.powerW, s.kwhPrice, s.wearPerHour, s.laborPerHour, s.failurePercent), s.currency) {
                    store.saveSettings(s.copy(powerW = it.powerW, kwhPrice = it.kwhPrice, wearPerHour = it.wearPerHour,
                        laborPerHour = it.laborPerHour, failurePercent = it.failurePercent))
                }
                NumField("Přirážka", s.markupPercent, { store.saveSettings(s.copy(markupPercent = it ?: 0.0)) },
                    Modifier.fillMaxWidth(), "%")
                Text("Cenu zaokrouhlit nahoru", style = MaterialTheme.typography.bodyMedium)
                Choices(listOf(0, 1, 5, 10, 50), s.roundTo, { if (it == 0) "Ne" else "Na $it" }) {
                    store.saveSettings(s.copy(roundTo = it))
                }
            }

            Section("Měna") {
                Choices(listOf("Kč", "€"), s.currency, { it }) { store.saveSettings(s.copy(currency = it)) }
            }
            Section("Vzhled") {
                Choices(ThemeMode.entries, s.theme, { it.label }) { store.saveSettings(s.copy(theme = it)) }
            }
            Section("Záloha", hint = "Zakázky jsou uložené jen v tomto telefonu.") {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton({ export.launch("zakazky-3d-${LocalDate.now()}.json") }, Modifier.weight(1f)) {
                        Text("Uložit zálohu")
                    }
                    OutlinedButton({ import.launch(arrayOf("application/json", "text/*", "application/octet-stream")) },
                        Modifier.weight(1f)) { Text("Obnovit") }
                }
            }
        }
    }
    pendingImport?.let { new ->
        ConfirmDialog("Obnovit zálohu?",
            "Současná data (zakázek: ${data.orders.size}) se nahradí zálohou (zakázek: ${new.orders.size}).",
            "Nahradit", { pendingImport = null }) { store.replaceAll(new); pendingImport = null; toast("Záloha obnovena") }
    }
}

/** Vlastní textový stav, aby ukládání nepřeskakovalo kurzorem. */
@Composable
private fun MaterialName(name: String, modifier: Modifier, onChange: (String) -> Unit) {
    var text by remember { mutableStateOf(name) }
    AppField("Materiál", text, { text = it; onChange(it) }, modifier)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun <T> Choices(options: List<T>, selected: T, label: (T) -> String, onSelect: (T) -> Unit) =
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { FilterChip(it == selected, { onSelect(it) }, { Text(label(it)) }) }
    }
