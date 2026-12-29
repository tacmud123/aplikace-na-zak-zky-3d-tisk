package cz.zakazky3d

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.time.LocalDate
import java.util.UUID
import kotlin.math.ceil

val AppJson = Json { ignoreUnknownKeys = true; encodeDefaults = true; coerceInputValues = true }

fun newId(): String = UUID.randomUUID().toString()

enum class Status(val label: String) {
    NEW("Nová"), PRINTING("Tiskne se"), DONE("Hotovo"), DELIVERED("Předáno")
}

enum class ThemeMode(val label: String) { DARK("Tmavý"), LIGHT("Světlý"), SYSTEM("Podle systému") }

@Serializable
data class Order(
    val id: String = newId(),
    val title: String = "",
    val customer: String = "",
    val contact: String = "",
    val links: List<String> = emptyList(),
    val note: String = "",
    val quantity: Int = 1,
    val status: Status = Status.NEW,
    val paid: Boolean = false,
    /** Termín dokončení jako LocalDate.toEpochDay(). */
    val deadline: Long? = null,
    /** Čas připomenutí v ms (epoch). */
    val remindAt: Long? = null,
    /** Připomenutí už bylo zobrazeno. */
    val reminded: Boolean = false,
    /** Cena pro zákazníka za celou zakázku. */
    val price: Double? = null,
    /** Vlastní náklady za celou zakázku. */
    val cost: Double? = null,
    val calc: Calc? = null,
    val createdAt: Long = System.currentTimeMillis(),
) {
    val active get() = status != Status.DELIVERED
    val overdue get() = (status == Status.NEW || status == Status.PRINTING) &&
        deadline != null && deadline < LocalDate.now().toEpochDay()
    val reminderPending get() = active && remindAt != null && !reminded
}

@Serializable
data class Filament(
    val id: String = newId(),
    val name: String = "PLA",
    val grams: Double = 0.0,
    val pricePerKg: Double = 0.0,
)

/** Vstupy kalkulačky. Filament a doba tisku jsou na kus, práce a další náklady na celou zakázku. */
@Serializable
data class Calc(
    val filaments: List<Filament> = emptyList(),
    val hours: Double = 0.0,
    val minutes: Double = 0.0,
    val quantity: Int = 1,
    val laborMinutes: Double = 0.0,
    val extras: Double = 0.0,
    val powerW: Double = 0.0,
    val kwhPrice: Double = 0.0,
    val wearPerHour: Double = 0.0,
    val laborPerHour: Double = 0.0,
    val failurePercent: Double = 0.0,
    val markupPercent: Double = 0.0,
    val roundTo: Int = 1,
)

data class CalcResult(
    val material: Double,
    val energy: Double,
    val wear: Double,
    val failure: Double,
    val labor: Double,
    val extras: Double,
    val cost: Double,
    val price: Double,
    val pricePerPiece: Double,
) {
    val profit get() = price - cost
}

fun Calc.compute(): CalcResult {
    val n = quantity.coerceAtLeast(1)
    val time = hours + minutes / 60.0
    val material = n * filaments.sumOf { it.grams / 1000.0 * it.pricePerKg }
    val energy = n * time * powerW / 1000.0 * kwhPrice
    val wear = n * time * wearPerHour
    val failure = (material + energy + wear) * failurePercent / 100.0
    val labor = laborMinutes / 60.0 * laborPerHour
    val cost = material + energy + wear + failure + labor + extras
    val price = roundUp(cost * (1 + markupPercent / 100.0), roundTo)
    return CalcResult(material, energy, wear, failure, labor, extras, cost, price, price / n)
}

/** Zaokrouhlí nahoru na násobek [step]; 0 = nezaokrouhlovat. */
fun roundUp(value: Double, step: Int): Double =
    // malá tolerance, aby 100,0000001 neskočilo na další násobek
    if (step <= 0) value else ceil(value / step - 1e-6) * step

@Serializable
data class Material(val id: String = newId(), val name: String, val pricePerKg: Double)

@Serializable
data class Settings(
    val currency: String = "Kč",
    val theme: ThemeMode = ThemeMode.DARK,
    val materials: List<Material> = listOf(
        Material("pla", "PLA", 500.0), Material("petg", "PETG", 500.0), Material("abs", "ABS", 550.0),
        Material("asa", "ASA", 650.0), Material("tpu", "TPU", 800.0),
    ),
    val powerW: Double = 150.0,
    val kwhPrice: Double = 6.0,
    val wearPerHour: Double = 5.0,
    val laborPerHour: Double = 200.0,
    val failurePercent: Double = 5.0,
    val markupPercent: Double = 30.0,
    val roundTo: Int = 1,
) {
    fun newFilament() = materials.firstOrNull()
        ?.let { Filament(name = it.name, pricePerKg = it.pricePerKg) } ?: Filament()

    fun newCalc(quantity: Int = 1) = Calc(
        filaments = listOf(newFilament()), quantity = quantity, powerW = powerW, kwhPrice = kwhPrice,
        wearPerHour = wearPerHour, laborPerHour = laborPerHour, failurePercent = failurePercent,
        markupPercent = markupPercent, roundTo = roundTo,
    )
}

@Serializable
data class Data(val orders: List<Order> = emptyList(), val settings: Settings = Settings())

fun Order.withCalc(c: Calc): Order {
    val r = c.compute()
    return copy(calc = c, quantity = c.quantity, price = r.price, cost = r.cost)
}
