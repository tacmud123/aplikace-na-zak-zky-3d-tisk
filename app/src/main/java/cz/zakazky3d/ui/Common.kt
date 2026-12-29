package cz.zakazky3d.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import cz.zakazky3d.*

inline fun <reified T> jsonSaver() =
    Saver<T, String>(save = { AppJson.encodeToString(it) }, restore = { AppJson.decodeFromString<T>(it) })

@Composable
fun statusColor(s: Status): Color = when (s) {
    Status.NEW -> MaterialTheme.colorScheme.onSurfaceVariant
    Status.PRINTING -> MaterialTheme.colorScheme.tertiary
    Status.DONE -> MaterialTheme.colorScheme.primary
    Status.DELIVERED -> MaterialTheme.colorScheme.onSurfaceVariant
}

/** Postup zakázky vykreslený jako vrstvy výtisku. */
@Composable
fun LayerProgress(status: Status, modifier: Modifier = Modifier, height: Dp = 4.dp) {
    val color = statusColor(status)
    val empty = MaterialTheme.colorScheme.outlineVariant
    Row(
        modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = "Stav: ${status.label}" },
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Status.entries.forEach {
            Box(Modifier.weight(1f).height(height).clip(RoundedCornerShape(2.dp))
                .background(if (it <= status) color else empty))
        }
    }
}

@Composable
fun Section(
    title: String, modifier: Modifier = Modifier, hint: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) = Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
    Column {
        Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
        if (hint != null) Text(hint, style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    content()
}

@Composable
fun Panel(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) =
    Surface(modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
    }

@Composable
fun fieldColors() = OutlinedTextFieldDefaults.colors(
    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
    errorContainerColor = MaterialTheme.colorScheme.surfaceContainer,
)

/** Číselné pole. Drží si vlastní text, aby šlo psát "12," i mazat do prázdna. */
@Composable
fun NumField(
    label: String, value: Double?, onChange: (Double?) -> Unit, modifier: Modifier = Modifier,
    suffix: String? = null, integer: Boolean = false, imeAction: ImeAction = ImeAction.Next,
) {
    var text by rememberSaveable { mutableStateOf(value?.let(::inputNumber).orEmpty()) }
    // Změna zvenčí (třeba výběr materiálu) přepíše text, vlastní psaní ne
    LaunchedEffect(value) {
        if ((parseNumber(text) ?: 0.0) != (value ?: 0.0)) text = value?.let(::inputNumber).orEmpty()
    }
    OutlinedTextField(
        value = text,
        onValueChange = {
            text = if (integer) it.filter { c -> c in '0'..'9' }.take(5) else cleanNumber(it)
            onChange(parseNumber(text))
        },
        modifier = modifier, singleLine = true,
        label = { Text(label, maxLines = 1) },
        suffix = suffix?.let { { Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant) } },
        keyboardOptions = KeyboardOptions(
            keyboardType = if (integer) KeyboardType.Number else KeyboardType.Decimal, imeAction = imeAction),
        shape = MaterialTheme.shapes.medium, colors = fieldColors(),
    )
}

@Composable
fun AppField(
    label: String, value: String, onChange: (String) -> Unit, modifier: Modifier = Modifier,
    singleLine: Boolean = true, minLines: Int = 1, error: String? = null, placeholder: String? = null,
    keyboard: KeyboardOptions = KeyboardOptions(imeAction = if (singleLine) ImeAction.Next else ImeAction.Default),
) = OutlinedTextField(
    value, onChange, modifier.fillMaxWidth(), singleLine = singleLine, minLines = minLines,
    label = { Text(label) }, placeholder = placeholder?.let { { Text(it) } },
    isError = error != null, supportingText = error?.let { { Text(it) } }, keyboardOptions = keyboard,
    shape = MaterialTheme.shapes.medium, colors = fieldColors(),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BackBar(title: String, onBack: () -> Unit, actions: @Composable RowScope.() -> Unit = {}) = TopAppBar(
    title = { Text(title, style = MaterialTheme.typography.titleLarge) },
    navigationIcon = {
        IconButton(onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Zpět") }
    },
    actions = actions,
)

@Composable
fun ConfirmDialog(title: String, text: String, confirm: String, onDismiss: () -> Unit, onConfirm: () -> Unit) =
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, style = MaterialTheme.typography.titleLarge) }, text = { Text(text) },
        confirmButton = {
            TextButton(onConfirm, colors = ButtonDefaults.textButtonColors(
                contentColor = MaterialTheme.colorScheme.error)) { Text(confirm) }
        },
        dismissButton = { TextButton(onDismiss) { Text("Zrušit") } },
    )

@Composable
fun ValueRow(label: String, value: String, strong: Boolean = false) =
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium,
            color = if (strong) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = if (strong) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium)
    }

fun Context.start(intent: Intent, failure: String) {
    try { startActivity(intent) } catch (_: ActivityNotFoundException) {
        Toast.makeText(this, failure, Toast.LENGTH_SHORT).show()
    }
}

fun Context.openLink(url: String) =
    start(Intent(Intent.ACTION_VIEW, url.toUri()), "Odkaz nejde otevřít, chybí prohlížeč")
