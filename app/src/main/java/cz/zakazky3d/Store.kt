package cz.zakazky3d

import android.app.Application
import android.content.Context
import android.util.AtomicFile
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.io.File

class App : Application() {
    lateinit var store: Store
        private set

    override fun onCreate() {
        super.onCreate()
        store = Store(this)
        Reminders.createChannel(this)
    }
}

val Context.store: Store get() = (applicationContext as App).store

/** Všechna data v jednom JSON souboru v soukromém úložišti aplikace. */
class Store(private val context: Context) {
    private val file = File(context.filesDir, "data.json")
    private val atomic = AtomicFile(file)
    private val state = MutableStateFlow(load())
    val data: StateFlow<Data> get() = state

    private fun load(): Data {
        val bytes = try { atomic.readFully() } catch (_: java.io.FileNotFoundException) { return Data() }
        return try {
            AppJson.decodeFromString<Data>(bytes.decodeToString())
        } catch (e: IllegalArgumentException) {
            // Poškozený soubor nepřepisovat, odložit stranou
            Log.e("Store", "Nečitelná data", e)
            file.copyTo(File(context.filesDir, "data-poskozena-${System.currentTimeMillis()}.json"))
            Data()
        }
    }

    @Synchronized
    private fun update(change: (Data) -> Data) {
        val next = change(state.value)
        val out = atomic.startWrite()
        try {
            out.write(AppJson.encodeToString(Data.serializer(), next).encodeToByteArray())
            atomic.finishWrite(out)
        } catch (e: java.io.IOException) {
            atomic.failWrite(out)
            throw e
        }
        state.value = next
    }

    fun order(id: String): Order? = state.value.orders.find { it.id == id }

    fun save(order: Order) {
        update { d ->
            if (d.orders.any { it.id == order.id }) d.copy(orders = d.orders.map { if (it.id == order.id) order else it })
            else d.copy(orders = d.orders + order)
        }
        Reminders.sync(context, order)
    }

    fun delete(order: Order) {
        update { d -> d.copy(orders = d.orders.filterNot { it.id == order.id }) }
        Reminders.cancel(context, order.id)
    }

    fun saveSettings(settings: Settings) = update { it.copy(settings = settings) }

    fun export(): String = AppJson.encodeToString(Data.serializer(), state.value)

    fun replaceAll(new: Data) {
        state.value.orders.forEach { Reminders.cancel(context, it.id) }
        update { new }
        new.orders.forEach { Reminders.sync(context, it) }
    }
}
