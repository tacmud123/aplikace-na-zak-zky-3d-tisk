package cz.zakazky3d

import android.app.AlarmManager
import android.app.Application
import android.app.NotificationManager
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import java.io.File
import java.time.LocalDate

/** Projde aplikaci jako uživatel. Snímky ukládá do app/build/screens. */
@RunWith(RobolectricTestRunner::class)
class FlowTest {
    @get:Rule val rule = createEmptyComposeRule()
    private val app get() = ApplicationProvider.getApplicationContext<Application>()
    private val store get() = app.store

    @Before fun permissions() {
        shadowOf(app).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
    }

    private fun launch(intent: Intent = Intent(app, MainActivity::class.java)) =
        ActivityScenario.launch<MainActivity>(intent)

    private fun ActivityScenario<MainActivity>.shot(name: String) {
        rule.waitForIdle()
        onActivity {
            val v = it.window.decorView
            val bmp = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
            v.draw(Canvas(bmp))
            File("build/screens").apply { mkdirs() }.resolve("$name.png").outputStream()
                .use { out -> bmp.compress(Bitmap.CompressFormat.PNG, 100, out) }
        }
    }

    private fun seed() {
        val today = LocalDate.now().toEpochDay()
        val s = store.data.value.settings
        val calc = s.newCalc(2).copy(filaments = listOf(s.newFilament().copy(grams = 142.0),
            Filament(name = "PETG", grams = 38.5, pricePerKg = 500.0)), hours = 6.0, minutes = 40.0,
            laborMinutes = 20.0, extras = 25.0)
        val soon = System.currentTimeMillis() + 86_400_000
        listOf(
            Order(id = "a", title = "Držák na sluchátka", customer = "Jana Dvořáková", contact = "777 123 456",
                links = listOf("https://makerworld.com/en/models/123456", "https://www.printables.com/model/98765-drzak"),
                note = "Černé tělo, zelené logo. Výplň 20 %, bez podpěr.", status = Status.PRINTING,
                deadline = today + 1, remindAt = soon).withCalc(calc),
            Order(title = "Organizér do šuplíku", customer = "Petr", price = 890.0, deadline = today - 2, quantity = 4),
            Order(title = "Květináč Voronoi", customer = "Klára", price = 320.0, status = Status.DONE, paid = true,
                deadline = today + 6, links = listOf("https://makerworld.com/x")),
            Order(title = "Náhradní kolečko k vysavači"),
            Order(title = "Figurka", status = Status.DELIVERED, paid = true, price = 250.0),
        ).forEach(store::save)
    }

    @Test fun novaZakazkaSKalkulackou() {
        launch().use { sc ->
            sc.shot("01-prazdno")
            rule.onNodeWithText("Nová zakázka").performClick()
            rule.onNodeWithText("Uložit zakázku").performClick()
            rule.onNodeWithText("Zadej název zakázky").assertExists()
            rule.onNodeWithText("Co se tiskne").performTextInput("Držák na telefon")
            rule.onNodeWithText("Vlož odkaz").performScrollTo().performTextInput("makerworld.com/en/models/1")
            rule.onNodeWithText("Spočítat v kalkulačce").performScrollTo().performClick()
            rule.onNodeWithText("Hmotnost").performTextInput("100")
            rule.onNodeWithText("Hodin").performScrollTo().performTextInput("2")
            sc.shot("02-vypocet")
            rule.onNodeWithText("Použít cenu").performClick()
            rule.onNodeWithText("Zítra v 9:00").performScrollTo().performClick()
            sc.shot("03-formular")
            rule.onNodeWithText("Uložit zakázku").performClick()
            rule.waitForIdle()
            val o = store.data.value.orders.single()
            assertEquals(listOf("https://makerworld.com/en/models/1"), o.links)
            // (50 + 1,8 + 10) × 1,05 × 1,3 = 84,357 → 85
            assertEquals(85.0, o.price!!, 0.0)
            val alarms = shadowOf(app.getSystemService(AlarmManager::class.java)).scheduledAlarms
            assertEquals(o.remindAt, alarms.single().triggerAtMs)
            // Data přežijí nové načtení ze souboru
            assertEquals(store.data.value, Store(app).data.value)
        }
    }

    @Test fun prehledADetail() {
        seed()
        launch().use { sc ->
            sc.shot("04-prehled")
            rule.onNodeWithText("Držák na sluchátka").performClick()
            sc.shot("05-detail")
            rule.onNodeWithText("Vytištěno").performClick()
            rule.waitForIdle()
            assertEquals(Status.DONE, store.order("a")!!.status)
            rule.onNodeWithContentDescription("Smazat").performClick()
            rule.onNodeWithText("Smazat").performClick()
            rule.waitForIdle()
            assertNull(store.order("a"))
            rule.onNodeWithText("Organizér do šuplíku").assertExists()
        }
    }

    @Test fun kalkulackaPrirazeni() {
        seed()
        launch().use { sc ->
            rule.onNodeWithText("Kalkulačka").performClick()
            rule.onNodeWithText("Hmotnost").performTextInput("80")
            sc.shot("06-kalkulacka")
            rule.onNodeWithText("Rozpis").performScrollTo()
            sc.shot("07-rozpis")
            rule.onNodeWithText("Přiřadit").performClick()
            rule.onNodeWithText("Náhradní kolečko k vysavači").performClick()
            rule.waitForIdle()
            assertEquals(55.0, store.data.value.orders.single { it.title.startsWith("Náhradní") }.price!!, 0.0)
        }
    }

    @Test fun nastaveniASvetlyVzhled() {
        seed()
        launch().use { sc ->
            rule.onNodeWithText("Nastavení").performClick()
            sc.shot("08-nastaveni")
            rule.onNodeWithText("Světlý").performScrollTo().performClick()
            rule.onNodeWithText("Zakázky").performClick()
            sc.shot("09-svetly")
        }
    }

    @Test fun sdilenyOdkaz() {
        val i = Intent(app, MainActivity::class.java).setAction(Intent.ACTION_SEND).setType("text/plain")
            .putExtra(Intent.EXTRA_TEXT, "Drak https://makerworld.com/en/models/77")
        launch(i).use { sc ->
            rule.onNodeWithText("makerworld.com/en/models/77").assertExists()
            rule.onNodeWithText("Drak").assertExists()
            sc.recreate()
            rule.onNodeWithText("Drak").assertExists()
        }
    }

    @Test fun pripominka() {
        store.save(Order(id = "r", title = "Test", remindAt = System.currentTimeMillis() + 60_000))
        ReminderReceiver().onReceive(app, Intent(Reminders.ACTION_FIRE).putExtra(Reminders.EXTRA_ORDER, "r"))
        val nm = shadowOf(app.getSystemService(NotificationManager::class.java))
        assertEquals(1, nm.size())
        assertTrue(store.order("r")!!.reminded)
        ReminderReceiver().onReceive(app, Intent(Reminders.ACTION_SNOOZE).putExtra(Reminders.EXTRA_ORDER, "r"))
        assertEquals(0, nm.size())
        assertTrue(store.order("r")!!.reminderPending)
        store.save(store.order("r")!!.copy(status = Status.DELIVERED))
        assertTrue(shadowOf(app.getSystemService(AlarmManager::class.java)).scheduledAlarms.isEmpty())
    }
}
