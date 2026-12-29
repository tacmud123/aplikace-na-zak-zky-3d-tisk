package cz.zakazky3d.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import cz.zakazky3d.*

@Composable
fun DetailScreen(
    order: Order, settings: Settings, onBack: () -> Unit, onChange: (Order) -> Unit,
    onDelete: () -> Unit, onEdit: () -> Unit,
) {
    val context = LocalContext.current
    var confirmDelete by remember { mutableStateOf(false) }
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Scaffold(topBar = {
        BackBar("Zakázka", onBack) {
            IconButton(onEdit) { Icon(Icons.Rounded.Edit, "Upravit") }
            IconButton({ confirmDelete = true }) { Icon(Icons.Rounded.DeleteOutline, "Smazat") }
        }
    }) { pad ->
        Column(
            Modifier.fillMaxSize().padding(pad).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            Column {
                Text(order.title, style = MaterialTheme.typography.headlineSmall)
                val sub = listOf(order.customer, order.contact).filter { it.isNotBlank() }.joinToString(" · ")
                if (sub.isNotEmpty()) SelectionContainer {
                    Text(sub, style = MaterialTheme.typography.bodyLarge, color = muted)
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                LayerProgress(order.status, height = 8.dp)
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Text(order.status.label, style = MaterialTheme.typography.titleLarge,
                        color = statusColor(order.status))
                    val next = Status.entries.getOrNull(order.status.ordinal + 1)
                    if (next != null) Button({ onChange(order.copy(status = next)) }) {
                        Text(when (next) {
                            Status.PRINTING -> "Začít tisk"
                            Status.DONE -> "Vytištěno"
                            else -> "Předat zákazníkovi"
                        })
                    }
                }
                if (order.status != Status.NEW) TextButton(
                    { onChange(order.copy(status = Status.entries[order.status.ordinal - 1])) },
                    contentPadding = PaddingValues(0.dp),
                ) { Text("Vrátit na: ${Status.entries[order.status.ordinal - 1].label}") }
            }

            Panel {
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Cena", style = MaterialTheme.typography.labelMedium, color = muted)
                        Text(order.price?.let { money(it, settings.currency) } ?: "Nezadána",
                            style = MaterialTheme.typography.displaySmall)
                    }
                    FilterChip(order.paid, { onChange(order.copy(paid = !order.paid)) },
                        { Text(if (order.paid) "Zaplaceno" else "Nezaplaceno") },
                        leadingIcon = if (order.paid) {
                            { Icon(Icons.Rounded.Check, null, Modifier.size(18.dp)) }
                        } else null)
                }
                if (order.quantity > 1) ValueRow("Počet kusů", "${order.quantity}")
                val price = order.price
                if (price != null && order.quantity > 1)
                    ValueRow("Cena za kus", money(price / order.quantity, settings.currency))
                order.cost?.let {
                    ValueRow("Náklady", money(it, settings.currency))
                    if (price != null) ValueRow("Zisk", money(price - it, settings.currency), strong = true)
                }
            }

            if (order.links.isNotEmpty()) Section("Odkazy na tisk") {
                order.links.forEach { link ->
                    Surface({ context.openLink(link) }, Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceContainer) {
                        Row(Modifier.padding(14.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Link, null, tint = MaterialTheme.colorScheme.primary)
                            Column(Modifier.weight(1f)) {
                                Text(linkHost(link), style = MaterialTheme.typography.titleSmall)
                                Text(link.substringAfter("://"), style = MaterialTheme.typography.bodySmall,
                                    color = muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Icon(Icons.AutoMirrored.Rounded.OpenInNew, "Otevřít", Modifier.size(18.dp), tint = muted)
                        }
                    }
                }
            }

            if (order.deadline != null || order.remindAt != null) Section("Termín a připomínka") {
                Panel {
                    order.deadline?.let {
                        ValueRow("Termín", formatDate(it))
                        if (order.overdue) Text("Zakázka je po termínu", color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodyMedium)
                    }
                    order.remindAt?.let {
                        ValueRow(if (order.reminded) "Připomenuto" else "Připomenout", formatDateTime(it))
                    }
                    if (order.reminderPending) NotificationWarning()
                }
            }

            if (order.note.isNotBlank()) Section("Poznámka") {
                SelectionContainer { Text(order.note, style = MaterialTheme.typography.bodyLarge) }
            }
            order.calc?.let { Section("Rozpis nákladů") { Panel { Breakdown(it, settings.currency) } } }
        }
    }
    if (confirmDelete) ConfirmDialog("Smazat zakázku?", "„${order.title}“ se smaže i s připomínkou. Nejde to vrátit.",
        "Smazat", { confirmDelete = false }) { confirmDelete = false; onDelete() }
}
