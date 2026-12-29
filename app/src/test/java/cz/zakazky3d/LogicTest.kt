package cz.zakazky3d

import cz.zakazky3d.ui.Filter
import cz.zakazky3d.ui.visibleOrders
import org.junit.Assert.*
import org.junit.Test

class LogicTest {
    private val calc = Calc(
        filaments = listOf(Filament(grams = 100.0, pricePerKg = 500.0), Filament(grams = 50.0, pricePerKg = 800.0)),
        hours = 4.0, minutes = 30.0, quantity = 2, laborMinutes = 30.0, extras = 20.0,
        powerW = 200.0, kwhPrice = 5.0, wearPerHour = 10.0, laborPerHour = 200.0,
        failurePercent = 10.0, markupPercent = 50.0, roundTo = 10,
    )

    @Test fun vypocet() {
        val r = calc.compute()
        assertEquals(180.0, r.material, 1e-9)   // 2 × (50 + 40)
        assertEquals(9.0, r.energy, 1e-9)       // 2 × 4,5 h × 0,2 kW × 5
        assertEquals(90.0, r.wear, 1e-9)        // 2 × 4,5 × 10
        assertEquals(27.9, r.failure, 1e-9)     // 10 % z 279
        assertEquals(100.0, r.labor, 1e-9)
        assertEquals(426.9, r.cost, 1e-9)
        assertEquals(650.0, r.price, 1e-9)      // 640,35 → nahoru na desítky
        assertEquals(325.0, r.pricePerPiece, 1e-9)
    }

    @Test fun zaokrouhleni() {
        assertEquals(100.0, roundUp(100.0000000001, 1), 0.0)
        assertEquals(101.0, roundUp(100.01, 1), 0.0)
        assertEquals(12.34, roundUp(12.34, 0), 0.0)
        assertEquals(0.0, Calc().compute().price, 0.0)
    }

    @Test fun cisla() {
        assertEquals("12,5", cleanNumber("12.5"))
        assertEquals("12,55", cleanNumber("1a2,5,5"))
        assertEquals(12.0, parseNumber("12,")!!, 0.0)
        assertNull(parseNumber(","))
        assertEquals("500", inputNumber(500.0))
        assertEquals("1\u00A0234,50\u00A0Kč", money(1234.5, "Kč"))
        assertEquals("650\u00A0Kč", money(650.0, "Kč"))
    }

    @Test fun odkazy() {
        val o = orderFromShared("Držák na sluchátka https://makerworld.com/en/models/123?from=share, mrkni", null)
        assertEquals(listOf("https://makerworld.com/en/models/123?from=share"), o.links)
        assertTrue(o.title.startsWith("Držák na sluchátka"))
        assertEquals("https://printables.com/model/1", normalizeLink(" printables.com/model/1 "))
        assertNull(normalizeLink("ahoj"))
        assertNull(normalizeLink("javascript://a.b"))
    }

    @Test fun razeniAHledani() {
        val a = Order(title = "A", deadline = 20); val b = Order(title = "B", deadline = 10)
        val c = Order(title = "C", customer = "Novák"); val d = Order(title = "D", status = Status.DELIVERED)
        assertEquals(listOf(b, a, c), visibleOrders(listOf(a, b, c, d), Filter.ACTIVE, ""))
        assertEquals(listOf(c), visibleOrders(listOf(a, b, c, d), Filter.DELIVERED, "novák"))
    }

    @Test fun zaloha() {
        val data = Data(listOf(Order(title = "X").withCalc(calc)))
        assertEquals(data, AppJson.decodeFromString<Data>(AppJson.encodeToString(Data.serializer(), data)))
    }
}
