package cz.zakazky3d.ui

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings as SystemSettings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.RequestPermission
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import cz.zakazky3d.*
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime

@Composable
fun EditScreen(initial: Order, isNew: Boolean, settings: Settings, onClose: () -> Unit, onSave: (Order) -> Unit) {
    val start by rememberSaveable(stateSaver = jsonSaver<Order>()) { mutableStateOf(initial) }
    var draft by rememberSaveable(stateSaver = jsonSaver<Order>()) { mutableStateOf(initial) }
    var linkText by rememberSaveable { mutableStateOf("") }
    var linkError by rememberSaveable { mutableStateOf(false) }
    var titleError by rememberSaveable { mutableStateOf(false) }
    var showCalc by rememberSaveable { mutableStateOf(false) }
    var confirmDiscard by rememberSaveable { mutableStateOf(false) }
    var pickDeadline by rememberSaveable { mutableStateOf(false) }
    var pickReminder by rememberSaveable { mutableStateOf(false) }
    val scroll = rememberScrollState()
    val scope = rememberCoroutineScope()

    if (showCalc) {
        CalculatorDialog(
            initial = (draft.calc ?: settings.newCalc()).copy(quantity = draft.quantity.coerceAtLeast(1)),
            settings = settings, onClose = { showCalc = false },
            onUse = { draft = draft.withCalc(it); showCalc = false },
        )
        return
    }

    val permission = rememberLauncherForActivityResult(RequestPermission()) {}
    fun setReminder(at: Long) {
        draft = draft.copy(remindAt = at, reminded = false)
        if (Build.VERSION.SDK_INT >= 33) permission.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
    fun addLink(): Boolean {
        if (linkText.isBlank()) return true
        val link = normalizeLink(linkText)
        linkError = link == null
        if (link != null) { draft = draft.copy(links = (draft.links + link).distinct()); linkText = "" }
        return link != null
    }
    fun close() { if (draft != start || linkText.isNotBlank() || isNew && draft.links.isNotEmpty()) confirmDiscard = true else onClose() }
    fun save() {
        titleError = draft.title.isBlank()
        if (titleError) scope.launch { scroll.animateScrollTo(0) }
        // Odkaz rozepsaný v poli se uloží také
        if (!addLink() || titleError) return
        onSave(draft.copy(title = draft.title.trim(), quantity = draft.quantity.coerceAtLeast(1)))
    }
    BackHandler { close() }

    Scaffold(
        topBar = { BackBar(if (isNew) "Nová zakázka" else "Upravit zakázku", ::close) },
        bottomBar = {
            Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
                Button(::save, Modifier.fillMaxWidth().navigationBarsPadding().imePadding()
                    .padding(16.dp, 12.dp).height(52.dp)) { Text("Uložit zakázku") }
            }
        },
    ) { pad ->
        Column(
            Modifier.fillMaxSize().padding(pad).verticalScroll(scroll).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(26.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                val words = KeyboardOptions(KeyboardCapitalization.Sentences, imeAction = ImeAction.Next)
                AppField("Co se tiskne", draft.title, { draft = draft.copy(title = it); titleError = false },
                    error = if (titleError) "Zadej název zakázky" else null, keyboard = words)
                AppField("Zákazník", draft.customer, { draft = draft.copy(customer = it) },
                    keyboard = words.copy(capitalization = KeyboardCapitalization.Words))
                AppField("Telefon, e-mail nebo jiný kontakt", draft.contact, { draft = draft.copy(contact = it) })
            }

            Section("Odkazy na tisk") {
                draft.links.forEach { link ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Link, null, tint = MaterialTheme.colorScheme.primary)
                        Text(link.substringAfter("://"), Modifier.weight(1f).padding(horizontal = 10.dp),
                            style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        IconButton({ draft = draft.copy(links = draft.links - link) }) {
                            Icon(Icons.Rounded.Close, "Odebrat odkaz")
                        }
                    }
                }
                OutlinedTextField(
                    linkText, { linkText = it; linkError = false }, Modifier.fillMaxWidth(), singleLine = true,
                    label = { Text("Vlož odkaz") }, placeholder = { Text("makerworld.com/…") },
                    isError = linkError,
                    supportingText = if (linkError) { { Text("Tohle nevypadá jako webový odkaz") } } else null,
                    trailingIcon = { IconButton({ addLink() }) { Icon(Icons.Rounded.Add, "Přidat odkaz") } },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { addLink() }),
                    shape = MaterialTheme.shapes.medium, colors = fieldColors(),
                )
            }

            Section("Cena") {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    NumField("Cena celkem", draft.price, { draft = draft.copy(price = it) }, Modifier.weight(1.6f),
                        suffix = settings.currency)
                    NumField("Kusů", draft.quantity.toDouble().takeIf { it > 0 },
                        { draft = draft.copy(quantity = it?.toInt() ?: 0) }, Modifier.weight(1f), integer = true)
                }
                val calc = draft.calc
                if (calc != null && draft.quantity > 0 && calc.quantity != draft.quantity)
                    Text("Výpočet platí pro ${calc.quantity} ks. Otevři kalkulačku a přepočítej ho.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.tertiary)
                else draft.cost?.let {
                    Text("Náklady ${money(it, settings.currency)}", style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                OutlinedButton({ showCalc = true }, Modifier.fillMaxWidth().height(48.dp)) {
                    Icon(Icons.Rounded.Calculate, null)
                    Spacer(Modifier.width(8.dp))
                    Text(if (calc == null) "Spočítat v kalkulačce" else "Upravit výpočet")
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Zaplaceno", Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                    Switch(draft.paid, { draft = draft.copy(paid = it) })
                }
            }

            Section("Termín a připomínka") {
                PickRow(Icons.Rounded.Event, "Termín dokončení", draft.deadline?.let(::formatDate),
                    { pickDeadline = true }) { draft = draft.copy(deadline = null) }
                PickRow(Icons.Rounded.NotificationsActive, "Připomenout", draft.remindAt?.let(::formatDateTime),
                    { pickReminder = true }) { draft = draft.copy(remindAt = null, reminded = false) }
                val now = LocalDateTime.now()
                val presets = listOfNotNull(
                    "Zítra v 9:00" to now.toLocalDate().plusDays(1).atTime(9, 0),
                    draft.deadline?.let { "Den před termínem" to LocalDate.ofEpochDay(it - 1).atTime(9, 0) },
                    draft.deadline?.let { "V den termínu" to LocalDate.ofEpochDay(it).atTime(9, 0) },
                ).filter { it.second > now }
                @OptIn(ExperimentalLayoutApi::class)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    presets.forEach { (label, time) ->
                        val ms = toMillis(time)
                        FilterChip(draft.remindAt == ms, { setReminder(ms) }, { Text(label) })
                    }
                }
                if (draft.reminderPending) NotificationWarning()
            }

            AppField("Poznámka", draft.note, { draft = draft.copy(note = it) }, singleLine = false, minLines = 3,
                placeholder = "Barva, materiál, výplň…",
                keyboard = KeyboardOptions(KeyboardCapitalization.Sentences))
        }
    }

    if (pickDeadline) DateDialog(draft.deadline, { pickDeadline = false }) {
        draft = draft.copy(deadline = it); pickDeadline = false
    }
    if (pickReminder) DateTimeDialog(draft.remindAt, { pickReminder = false }) { setReminder(it); pickReminder = false }
    if (confirmDiscard) ConfirmDialog("Zahodit změny?", "Neuložené údaje se ztratí.", "Zahodit",
        { confirmDiscard = false }) { confirmDiscard = false; onClose() }
}

@Composable
private fun PickRow(icon: ImageVector, label: String, value: String?, onPick: () -> Unit, onClear: () -> Unit) =
    Surface(onPick, Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainer) {
        Row(Modifier.heightIn(min = 60.dp).padding(start = 14.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = if (value != null) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurfaceVariant)
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(label, style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(value ?: "Nenastaveno", style = MaterialTheme.typography.bodyLarge)
            }
            if (value != null) IconButton(onClear) { Icon(Icons.Rounded.Close, "Zrušit: $label") }
        }
    }

/** Upozorní, když jsou oznámení aplikace v systému vypnutá. */
@Composable
fun NotificationWarning() {
    val context = LocalContext.current
    var allowed by remember { mutableStateOf(Reminders.notificationsAllowed(context)) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { allowed = Reminders.notificationsAllowed(context) }
    if (allowed) return
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("Oznámení jsou vypnutá, připomínka se nezobrazí.", Modifier.weight(1f),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        TextButton({
            context.start(Intent(SystemSettings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(SystemSettings.EXTRA_APP_PACKAGE, context.packageName), "Nastavení nejde otevřít")
        }) { Text("Zapnout") }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateDialog(value: Long?, onDismiss: () -> Unit, onPick: (Long) -> Unit) {
    // DatePicker pracuje s půlnocí v UTC
    val state = rememberDatePickerState((value ?: LocalDate.now().toEpochDay()) * 86_400_000L)
    DatePickerDialog(onDismiss, {
        TextButton({ state.selectedDateMillis?.let { onPick(it / 86_400_000L) } }) { Text("Vybrat") }
    }, dismissButton = { TextButton(onDismiss) { Text("Zrušit") } }) { DatePicker(state) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateTimeDialog(value: Long?, onDismiss: () -> Unit, onPick: (Long) -> Unit) {
    val start = value?.takeIf { it > System.currentTimeMillis() }?.let(::toLocal)
        ?: LocalDateTime.now().plusHours(1).withMinute(0)
    var day by rememberSaveable { mutableStateOf<Long?>(null) }
    val picked = day
    if (picked == null) {
        DateDialog(start.toLocalDate().toEpochDay(), onDismiss) { day = it }
        return
    }
    val time = rememberTimePickerState(start.hour, start.minute, is24Hour = true)
    val result = LocalDate.ofEpochDay(picked).atTime(time.hour, time.minute)
    val past = result <= LocalDateTime.now()
    AlertDialog(onDismiss,
        title = { Text(formatDate(picked), style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
                TimeInput(time)
                if (past) Text("Tento čas už uplynul", color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = { TextButton({ onPick(toMillis(result)) }, enabled = !past) { Text("Nastavit") } },
        dismissButton = { TextButton({ day = null }) { Text("Změnit den") } })
}
