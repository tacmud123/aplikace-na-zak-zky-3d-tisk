package cz.zakazky3d.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import cz.zakazky3d.*

/** Samostatná kalkulačka na záložce, výsledek jde přiřadit k zakázce. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalculatorTab(
    data: Data, bottomBar: @Composable () -> Unit, onNewOrder: (Calc) -> Unit, onAssign: (Order, Calc) -> Unit,
) {
    var calc by rememberSaveable(stateSaver = jsonSaver<Calc>()) { mutableStateOf(data.settings.newCalc()) }
    var generation by rememberSaveable { mutableIntStateOf(0) }
    var choosing by rememberSaveable { mutableStateOf(false) }
    Scaffold(bottomBar = {
        Column {
            ResultBar(calc, data.settings.currency, "Přiřadit") { choosing = true }
            bottomBar()
        }
    }) { pad ->
        Column(Modifier.fillMaxSize().padding(pad).consumeWindowInsets(pad).imePadding()
            .verticalScroll(rememberScrollState()).padding(16.dp)) {
            Row(Modifier.fillMaxWidth().padding(bottom = 16.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Text("Kalkulačka", style = MaterialTheme.typography.headlineMedium)
                TextButton({ calc = data.settings.newCalc(); generation++ }) { Text("Vynulovat") }
            }
            key(generation) { CalcForm(calc, data.settings) { calc = it } }
        }
    }
    if (choosing) ModalBottomSheet({ choosing = false }) {
        Text("Přiřadit cenu k zakázce", Modifier.padding(horizontal = 24.dp),
            style = MaterialTheme.typography.titleLarge)
        val colors = ListItemDefaults.colors(containerColor = androidx.compose.ui.graphics.Color.Transparent)
        LazyColumn(contentPadding = PaddingValues(8.dp)) {
            item {
                Surface({ choosing = false; onNewOrder(calc) }, color = androidx.compose.ui.graphics.Color.Transparent) {
                    ListItem({ Text("Nová zakázka") }, colors = colors, leadingContent = {
                        Icon(Icons.Rounded.Add, null, tint = MaterialTheme.colorScheme.primary)
                    })
                }
            }
            items(visibleOrders(data.orders, Filter.ACTIVE, ""), key = { it.id }) { o ->
                Surface({ choosing = false; onAssign(o, calc) }, color = androidx.compose.ui.graphics.Color.Transparent) {
                    ListItem({ Text(o.title, maxLines = 1, overflow = TextOverflow.Ellipsis) }, colors = colors,
                        supportingContent = if (o.customer.isBlank()) null else { { Text(o.customer) } },
                        trailingContent = { Text(o.price?.let { money(it, data.settings.currency) } ?: "Bez ceny") })
                }
            }
        }
    }
}

/** Kalkulačka otevřená z formuláře zakázky. */
@Composable
fun CalculatorDialog(initial: Calc, settings: Settings, onClose: () -> Unit, onUse: (Calc) -> Unit) {
    var calc by rememberSaveable(stateSaver = jsonSaver<Calc>()) { mutableStateOf(initial) }
    BackHandler(onBack = onClose)
    Scaffold(
        topBar = { BackBar("Výpočet ceny", onClose) },
        bottomBar = {
            Box(Modifier.navigationBarsPadding().imePadding()) {
                ResultBar(calc, settings.currency, "Použít cenu") { onUse(calc) }
            }
        },
    ) { pad ->
        Column(Modifier.fillMaxSize().padding(pad).verticalScroll(rememberScrollState()).padding(16.dp)) {
            CalcForm(calc, settings) { calc = it }
        }
    }
}

@Composable
private fun ResultBar(calc: Calc, currency: String, action: String, onAction: () -> Unit) {
    val r = calc.compute()
    Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Row(Modifier.fillMaxWidth().padding(16.dp, 12.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(money(r.price, currency), style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.primary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(if (calc.quantity > 1) "${money(r.pricePerPiece, currency)} za kus"
                    else "náklady ${money(r.cost, currency)}",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Button(onAction, Modifier.height(48.dp), enabled = r.price > 0) { Text(action) }
        }
    }
}

private fun Double.orBlank() = takeIf { it != 0.0 }

@Composable
fun CalcForm(calc: Calc, settings: Settings, onChange: (Calc) -> Unit) {
    val cur = settings.currency
    val gap = Arrangement.spacedBy(10.dp)
    var showRates by rememberSaveable { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(26.dp)) {
        Section("Filament", hint = "Spotřeba na jeden kus i s podpěrami a odpadem z AMS") {
            calc.filaments.forEach { f ->
                key(f.id) {
                    FilamentRow(f, settings, canRemove = calc.filaments.size > 1,
                        onRemove = { onChange(calc.copy(filaments = calc.filaments - f)) },
                        onChange = { new -> onChange(calc.copy(filaments = calc.filaments.map { if (it.id == f.id) new else it })) })
                }
            }
            TextButton({ onChange(calc.copy(filaments = calc.filaments + settings.newFilament())) }) {
                Icon(Icons.Rounded.Add, null)
                Spacer(Modifier.width(8.dp))
                Text("Přidat další filament")
            }
        }
        Section("Tisk") {
            Row(horizontalArrangement = gap) {
                NumField("Hodin", calc.hours.orBlank(), { onChange(calc.copy(hours = it ?: 0.0)) }, Modifier.weight(1f), "h")
                NumField("Minut", calc.minutes.orBlank(), { onChange(calc.copy(minutes = it ?: 0.0)) }, Modifier.weight(1f), "min")
                NumField("Kusů", calc.quantity.toDouble().orBlank(), { onChange(calc.copy(quantity = it?.toInt() ?: 0)) },
                    Modifier.weight(1f), integer = true)
            }
            Text("Doba tisku je na jeden kus.", style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Section("Práce a další náklady", hint = "Za celou zakázku") {
            Row(horizontalArrangement = gap) {
                NumField("Minuty práce", calc.laborMinutes.orBlank(), { onChange(calc.copy(laborMinutes = it ?: 0.0)) },
                    Modifier.weight(1f), "min")
                NumField("Obal, díly…", calc.extras.orBlank(), { onChange(calc.copy(extras = it ?: 0.0)) },
                    Modifier.weight(1f), cur)
            }
        }
        Section("Přirážka") {
            Row(horizontalArrangement = gap, verticalAlignment = Alignment.CenterVertically) {
                Slider(calc.markupPercent.toFloat().coerceIn(0f, 200f),
                    { onChange(calc.copy(markupPercent = Math.round(it / 5) * 5.0)) },
                    Modifier.weight(1f), valueRange = 0f..200f)
                NumField("Přirážka", calc.markupPercent, { onChange(calc.copy(markupPercent = it ?: 0.0)) },
                    Modifier.width(116.dp), "%")
            }
        }
        Column {
            TextButton({ showRates = !showRates }, contentPadding = PaddingValues(0.dp)) {
                Text("Sazby pro tento výpočet")
                Icon(if (showRates) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, null)
            }
            AnimatedVisibility(showRates) {
                RateFields(Rates(calc.powerW, calc.kwhPrice, calc.wearPerHour, calc.laborPerHour, calc.failurePercent), cur) {
                    onChange(calc.copy(powerW = it.powerW, kwhPrice = it.kwhPrice, wearPerHour = it.wearPerHour,
                        laborPerHour = it.laborPerHour, failurePercent = it.failurePercent))
                }
            }
        }
        Section("Rozpis") { Panel { Breakdown(calc, cur) } }
    }
}

data class Rates(val powerW: Double, val kwhPrice: Double, val wearPerHour: Double, val laborPerHour: Double,
    val failurePercent: Double)

@Composable
fun RateFields(r: Rates, currency: String, onChange: (Rates) -> Unit) =
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        val gap = Arrangement.spacedBy(10.dp)
        Row(horizontalArrangement = gap) {
            NumField("Příkon tiskárny", r.powerW, { onChange(r.copy(powerW = it ?: 0.0)) }, Modifier.weight(1f), "W")
            NumField("Elektřina", r.kwhPrice, { onChange(r.copy(kwhPrice = it ?: 0.0)) }, Modifier.weight(1f), "$currency/kWh")
        }
        Row(horizontalArrangement = gap) {
            NumField("Opotřebení", r.wearPerHour, { onChange(r.copy(wearPerHour = it ?: 0.0)) }, Modifier.weight(1f), "$currency/h")
            NumField("Moje práce", r.laborPerHour, { onChange(r.copy(laborPerHour = it ?: 0.0)) }, Modifier.weight(1f), "$currency/h")
        }
        NumField("Rezerva na nepovedené tisky", r.failurePercent, { onChange(r.copy(failurePercent = it ?: 0.0)) },
            Modifier.fillMaxWidth(), "%")
    }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FilamentRow(f: Filament, settings: Settings, canRemove: Boolean, onRemove: () -> Unit, onChange: (Filament) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Panel {
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
            ExposedDropdownMenuBox(open, { open = it }, Modifier.weight(1f)) {
                OutlinedTextField(f.name, {}, Modifier.fillMaxWidth().menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
                    readOnly = true, singleLine = true, label = { Text("Materiál") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(open) },
                    shape = MaterialTheme.shapes.medium, colors = fieldColors())
                ExposedDropdownMenu(open, { open = false }) {
                    settings.materials.forEach { m ->
                        DropdownMenuItem({ Text("${m.name} · ${money(m.pricePerKg, settings.currency)}/kg") },
                            { onChange(f.copy(name = m.name, pricePerKg = m.pricePerKg)); open = false })
                    }
                }
            }
            if (canRemove) IconButton(onRemove) { Icon(Icons.Rounded.DeleteOutline, "Odebrat filament") }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            NumField("Hmotnost", f.grams.orBlank(), { onChange(f.copy(grams = it ?: 0.0)) }, Modifier.weight(1f), "g")
            NumField("Cena", f.pricePerKg.orBlank(), { onChange(f.copy(pricePerKg = it ?: 0.0)) }, Modifier.weight(1f),
                "${settings.currency}/kg")
        }
    }
}

@Composable
fun Breakdown(calc: Calc, currency: String) {
    val r = calc.compute()
    ValueRow("Filament", money(r.material, currency))
    ValueRow("Elektřina", money(r.energy, currency))
    ValueRow("Opotřebení tiskárny", money(r.wear, currency))
    if (r.failure > 0) ValueRow("Rezerva na nepovedené tisky", money(r.failure, currency))
    if (r.labor > 0) ValueRow("Práce", money(r.labor, currency))
    if (r.extras > 0) ValueRow("Další náklady", money(r.extras, currency))
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    ValueRow("Náklady celkem", money(r.cost, currency), strong = true)
    ValueRow("Zisk", money(r.profit, currency))
    ValueRow("Vypočtená cena", money(r.price, currency), strong = true)
}
