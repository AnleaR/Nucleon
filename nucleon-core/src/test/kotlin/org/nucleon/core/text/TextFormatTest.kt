package org.nucleon.core.text

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.nucleon.api.text.formatDate
import org.nucleon.api.text.formatDuration
import org.nucleon.api.text.formatNumber
import org.nucleon.api.text.pluralize
import org.nucleon.api.text.withPlural
import java.time.ZoneId

/** Тесты чистых текст-утилит. */
class TextFormatTest {

    @Test
    fun `числа форматируются с разделителем тысяч`() {
        assertEquals("1.234.567,5", formatNumber(1234567.5))
        assertEquals("1.000", formatNumber(1000L))
        assertEquals("42", formatNumber(42))
    }

    @Test
    fun `длительность — полная и минимальная`() {
        assertEquals("1 дн. 1 ч. 1 мин. 1 сек.", formatDuration(90061))
        assertEquals("1 дн.", formatDuration(90061, full = false))
        assertEquals("2 мин.", formatDuration(120, full = false))
        assertEquals("0 сек.", formatDuration(0))
        assertEquals("∞", formatDuration(-1))
    }

    @Test
    fun `русская плюрализация`() {
        assertEquals("люм", pluralize(1, "люм", "люма", "люмов"))
        assertEquals("люма", pluralize(2, "люм", "люма", "люмов"))
        assertEquals("люмов", pluralize(5, "люм", "люма", "люмов"))
        assertEquals("люмов", pluralize(11, "люм", "люма", "люмов"))
        assertEquals("люмов", pluralize(20, "люм", "люма", "люмов"))
        assertEquals("люм", pluralize(21, "люм", "люма", "люмов"))
        assertEquals("люма", pluralize(22, "люм", "люма", "люмов"))
        assertEquals("5 люмов", withPlural(5, "люм", "люма", "люмов"))
    }

    @Test
    fun `дата форматируется в заданной зоне`() {
        assertEquals("1970", formatDate(0, "yyyy", ZoneId.of("UTC")))
    }
}
