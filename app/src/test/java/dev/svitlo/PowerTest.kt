package dev.svitlo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class PowerTest {

    private val html = """
        <html><body>
        <h1>Прогноз ГПВ на 12 грудня (ОНОВЛЕНО, 15:37)</h1>
        <p>За розпорядженням НЕК «Укренерго» 12.12.2026 р. будуть застосовані графіки погодинних відключень (оновлення 15:37).</p>
        <p>Підчерга 1.1 – 13:30-19:00; 21:00-24:00.</p>
        <p>Підчерга 6.2 – 12:00-16:00; 19:00-24:00.</p>
        <p>Зверніть увагу, це прогноз відключень.</p>
        </body></html>
    """.trimIndent()

    @Test
    fun parsesWindows() {
        val schedule = PowerRepo.parse(html, LocalDate.of(2026, 12, 12))!!
        assertEquals("15:37", schedule.updated)
        assertTrue(schedule.active)
        val windows = schedule.windows.getValue("6.2")
        assertEquals(2, windows.size)
        assertEquals(12 * 60, windows[0].startMin)
        assertEquals(16 * 60, windows[0].endMin)
        assertEquals(19 * 60, windows[1].startMin)
        assertEquals(24 * 60, windows[1].endMin)
        assertEquals(2, schedule.windows.getValue("1.1").size)
    }

    @Test
    fun detectsNoOutagesDay() {
        val text = """
            <p>За розпорядженням НЕК «Укренерго» графіки погодинних відключень не застосовуються.</p>
            <p>Зверніть увагу, це прогноз.</p>
        """.trimIndent()
        val schedule = PowerRepo.parse(text, LocalDate.of(2026, 12, 12))!!
        assertFalse(schedule.active)
        assertTrue(schedule.windows.isEmpty())
    }

    @Test
    fun normalizesStreetNames() {
        assertEquals("майборського", PowerDb.normStreet("вул. Майборського"))
        assertEquals("майборського", PowerDb.normStreet("вулиця Майборського"))
        assertEquals("соборна", PowerDb.normStreet("вул. Соборна"))
        assertEquals("13/2", PowerDb.normHouse("13/2"))
        assertEquals("13/2", PowerDb.normHouse(" 13 / 2 "))
    }
}
