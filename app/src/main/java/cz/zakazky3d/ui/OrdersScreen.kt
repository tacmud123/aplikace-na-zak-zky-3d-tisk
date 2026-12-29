package cz.zakazky3d.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import cz.zakazky3d.*

enum class Filter(val label: String, val test: (Order) -> Boolean) {
    ACTIVE("Aktivní", { it.active }),
    NEW("Nové", { it.status == Status.NEW }),
    PRINTING("Tisknou se", { it.status == Status.PRINTING }),
    DONE("Hotové", { it.status == Status.DONE }),
    UNPAID("Nezaplacené", { !it.paid && (it.price ?: 0.0) > 0 }),
    DELIVERED("Předané", { it.status == Status.DELIVERED }),
}

fun visibleOrders(orders: List<Order>, filter: Filter, query: String): List<Order> {
    val q = query.trim()
    return orders.filter { o ->
        // Hledání prochází všechny zakázky bez ohledu na filtr
        if (q.isEmpty()) filter.test(o)
        else (listOf(o.title, o.customer, o.contact, o.note) + o.links).any { it.contains(q, ignoreCase = true) }
    }.sortedWith(compareBy<Order> { !it.active }.thenBy { it.deadline ?: Long.MAX_VALUE }
        .thenByDescending { it.createdAt })
}

@Composable
fun OrdersScreen(data: Data, bottomBar: @Composable () -> Unit, onOpen: (String) -> Unit, onNew: () -> Unit) {
    var filter by rememberSaveable { mutableStateOf(Filter.ACTIVE) }
    var query by rememberSaveable { mutableStateOf("") }
    val shown = remember(data.orders, filter, query) { visibleOrders(data.orders, filter, query) }
    Scaffold(
        bottomBar = bottomBar,
        floatingActionButton = {
            ExtendedFloatingActionButton(onNew, containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary) {
                Icon(Icons.Rounded.Add, null)
                Spacer(Modifier.width(8.dp))
                Text("Nová zakázka")
            }
        },
    ) { pad ->
        LazyColumn(
            Modifier.fillMaxSize().padding(pad).consumeWindowInsets(pad).imePadding(),
            contentPadding = PaddingValues(16.dp, 16.dp, 16.dp, 96.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item { Header(data) }
            if (data.orders.isNotEmpty()) {
                item {
                    OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), singleLine = true,
                        placeholder = { Text("Hledat název, zákazníka, odkaz") },
                        leadingIcon = { Icon(Icons.Rounded.Search, null) },
                        trailingIcon = if (query.isEmpty()) null else {
                            { IconButton({ query = "" }) { Icon(Icons.Rounded.Close, "Smazat hledání") } }
                        },
                        shape = MaterialTheme.shapes.medium, colors = fieldColors())
                }
                if (query.isBlank()) item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(Filter.entries) { f ->
                            FilterChip(filter == f, { filter = f },
                                { Text("${f.label} ${data.orders.count(f.test)}") })
                        }
                    }
                }
            }
            items(shown, key = { it.id }) { OrderCard(it, data.settings.currency, Modifier.animateItem()) { onOpen(it.id) } }
            if (shown.isEmpty()) item {
                if (data.orders.isEmpty()) Empty("Zatím žádná zakázka",
                    "Přidej první tlačítkem dole, nebo v MakerWorldu či prohlížeči zvol Sdílet a vyber Zakázky 3D.")
                else Empty("Nic tu není", if (query.isBlank()) "V tomto filtru není žádná zakázka."
                    else "Hledání nic nenašlo.")
            }
        }
    }
}

@Composable
private fun Header(data: Data) {
    val active = data.orders.count { it.active }
    val overdue = data.orders.count { it.overdue }
    val unpaid = data.orders.filter { !it.paid }.sumOf { it.price ?: 0.0 }
    Column(Modifier.padding(bottom = 6.dp)) {
        Text("Zakázky", style = MaterialTheme.typography.headlineMedium)
        if (data.orders.isNotEmpty()) Row(Modifier.fillMaxWidth().padding(top = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Stat("Nezaplaceno", money(unpaid, data.settings.currency), Modifier.weight(1.6f),
                MaterialTheme.colorScheme.primary)
            Stat("Aktivní", "$active", Modifier.weight(1f))
            Stat("Po termínu", "$overdue", Modifier.weight(1f),
                if (overdue > 0) MaterialTheme.colorScheme.error else Color.Unspecified)
        }
    }
}

@Composable
private fun Stat(label: String, value: String, modifier: Modifier, color: Color = Color.Unspecified) =
    Column(modifier) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.headlineSmall, color = color, maxLines = 1,
            overflow = TextOverflow.Ellipsis)
    }

@Composable
private fun Empty(title: String, text: String) = Column(
    Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 72.dp),
    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp),
) {
    Icon(Icons.Rounded.Layers, null, Modifier.size(48.dp), tint = MaterialTheme.colorScheme.outline)
    Text(title, style = MaterialTheme.typography.titleLarge)
    Text(text, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center,
        color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun OrderCard(order: Order, currency: String, modifier: Modifier, onClick: () -> Unit) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Surface(onClick, modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.padding(16.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.weight(1f)) {
                    Text(order.title, style = MaterialTheme.typography.titleMedium, maxLines = 2,
                        overflow = TextOverflow.Ellipsis)
                    val sub = listOfNotNull(order.customer.ifBlank { null },
                        order.quantity.takeIf { it > 1 }?.let { "$it ks" }).joinToString(" · ")
                    if (sub.isNotEmpty()) Text(sub, style = MaterialTheme.typography.bodyMedium, color = muted,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(order.price?.let { money(it, currency) } ?: "Bez ceny",
                        style = MaterialTheme.typography.titleMedium,
                        color = if (order.price == null) muted else MaterialTheme.colorScheme.onSurface)
                    if (order.paid) Text("Zaplaceno", style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary)
                }
            }
            LayerProgress(order.status, Modifier.padding(top = 14.dp, bottom = 10.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Text(order.status.label, Modifier.weight(1f), style = MaterialTheme.typography.labelMedium,
                    color = statusColor(order.status))
                if (order.links.isNotEmpty()) Meta(Icons.Rounded.Link, "${order.links.size}", muted, "Počet odkazů")
                if (order.reminderPending) Icon(Icons.Rounded.NotificationsActive, "Připomínka nastavena",
                    Modifier.size(16.dp), tint = muted)
                order.deadline?.let {
                    Meta(Icons.Rounded.Event, if (order.active) relativeDeadline(it) else formatDate(it),
                        if (order.overdue) MaterialTheme.colorScheme.error else muted, "Termín")
                }
            }
        }
    }
}

@Composable
private fun Meta(icon: ImageVector, text: String, color: Color, description: String) =
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Icon(icon, description, Modifier.size(16.dp), tint = color)
        Text(text, style = MaterialTheme.typography.labelMedium, color = color)
    }
