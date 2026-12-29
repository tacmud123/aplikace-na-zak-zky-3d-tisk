package cz.zakazky3d

import java.math.BigDecimal
import java.text.NumberFormat
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

val Cs: Locale = Locale.forLanguageTag("cs-CZ")

fun money(value: Double, currency: String): String {
    val f = NumberFormat.getNumberInstance(Cs)
    val whole = Math.abs(value - Math.rint(value)) < 0.005
    f.minimumFractionDigits = if (whole) 0 else 2
    f.maximumFractionDigits = if (whole) 0 else 2
    return "${f.format(value)}\u00A0$currency"
}

/** Číslo do vstupního pole: bez zbytečných nul, s desetinnou čárkou. */
fun inputNumber(value: Double): String =
    BigDecimal.valueOf(value).setScale(4, java.math.RoundingMode.HALF_UP)
        .stripTrailingZeros().toPlainString().replace('.', ',')

fun parseNumber(text: String): Double? = text.replace(',', '.').toDoubleOrNull()

/** Propustí jen číslice a jeden oddělovač desetin. */
fun cleanNumber(text: String): String {
    var sep = false
    return text.filter { c ->
        when {
            c in '0'..'9' -> true
            c == ',' || c == '.' -> !sep.also { sep = true }
            else -> false
        }
    }.replace('.', ',').take(12)
}

private val DateFmt = DateTimeFormatter.ofPattern("EEE d. M. yyyy", Cs)
private val DateTimeFmt = DateTimeFormatter.ofPattern("EEE d. M. yyyy H:mm", Cs)

fun formatDate(epochDay: Long): String = LocalDate.ofEpochDay(epochDay).format(DateFmt)
fun toLocal(ms: Long): LocalDateTime = LocalDateTime.ofInstant(Instant.ofEpochMilli(ms), ZoneId.systemDefault())
fun toMillis(t: LocalDateTime): Long = t.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
fun formatDateTime(ms: Long): String = toLocal(ms).format(DateTimeFmt)

fun relativeDeadline(epochDay: Long): String = when (val d = epochDay - LocalDate.now().toEpochDay()) {
    0L -> "Dnes"
    1L -> "Zítra"
    in 2L..4L -> "Za $d dny"
    in 5L..14L -> "Za $d dní"
    -1L -> "Včera"
    in -14L..-2L -> "Před ${-d} dny"
    else -> formatDate(epochDay)
}

private val UrlRegex = Regex("""https?://[^\s<>"]+""", RegexOption.IGNORE_CASE)

/** Z textu sdíleného jinou aplikací vytáhne odkazy a zbytek použije jako název. */
fun orderFromShared(text: String, subject: String?): Order {
    val links = UrlRegex.findAll(text).map { it.value.trimEnd('.', ',', ')', ';') }.distinct().toList()
    val rest = UrlRegex.replace(text, " ").replace(Regex("\\s+"), " ").trim(' ', '-', '|', ':', '\n')
    val title = subject?.trim().orEmpty().ifEmpty { rest }.take(80)
    return Order(title = title, links = links)
}

/** Doplní https:// a odmítne vše, co nevypadá jako webový odkaz. */
fun normalizeLink(raw: String): String? {
    val t = raw.trim()
    if (t.isEmpty() || t.any { it.isWhitespace() }) return null
    val url = if (t.startsWith("http://", true) || t.startsWith("https://", true)) t
    else if ("://" in t) return null else "https://$t"
    val host = url.substringAfter("://").substringBefore('/').substringBefore('?')
    return url.takeIf { host.contains('.') && !host.startsWith('.') && !host.endsWith('.') }
}

fun linkHost(url: String): String =
    url.substringAfter("://").substringBefore('/').substringBefore('?').removePrefix("www.")
