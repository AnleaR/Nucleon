package org.nucleon.core.playerdata

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.nucleon.api.playerdata.DataContainer
import org.nucleon.api.playerdata.Expiry
import kotlin.time.Duration.Companion.seconds

/** Тесты логики TTL и JSON round-trip DataContainer. */
class DataContainerTest {

    @Test
    fun `вечное значение живёт, временное истекает`() {
        var clock = 0L
        val data = DataContainer { clock }

        data.set("color", "#ff0000", Expiry.Never)
        data.set("boost", "x2", Expiry.After(10.seconds))

        clock = 5_000
        assertEquals("#ff0000", data.get("color"))
        assertEquals("x2", data.get("boost"), "ещё не истекло")

        clock = 10_000
        assertNull(data.get("boost"), "истекло ровно в срок")
        assertEquals("#ff0000", data.get("color"), "вечное осталось")
    }

    @Test
    fun `untilWipe не истекает по времени, но снимается вайпом`() {
        var clock = 0L
        val data = DataContainer { clock }
        data.set("season_pass", "gold", Expiry.UntilWipe)

        clock = 999_999_999
        assertEquals("gold", data.get("season_pass"), "по времени не истекает")

        data.clearUntilWipe()
        assertNull(data.get("season_pass"), "снят при вайпе")
    }

    @Test
    fun `JSON round-trip сохраняет значения и сроки`() {
        // Реальные часы: expiresAt считается от системного времени, чтобы
        // восстановленный контейнер (тоже на системных часах) был консистентен.
        val data = DataContainer()
        data.set("plain", "hello, world = ok", Expiry.Never) // спецсимволы, ломавшие старый парсер
        data.set("temp", "v", Expiry.After(10.seconds))
        data.set("season", "s", Expiry.UntilWipe)

        val json = PlayerDataCodec.toJson(data)
        val restored = PlayerDataCodec.fromJson(json)

        assertEquals("hello, world = ok", restored.get("plain"))
        assertEquals("v", restored.get("temp"))
        assertEquals("s", restored.get("season"))
    }

    @Test
    fun `истёкшие в снимок и JSON не попадают`() {
        var clock = 0L
        val data = DataContainer { clock }
        data.set("temp", "v", Expiry.After(1.seconds))
        clock = 5_000

        assertTrue(data.snapshot().isEmpty())
        assertFalse(PlayerDataCodec.toJson(data).contains("temp"))
    }
}
