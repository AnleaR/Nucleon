package org.nucleon.util

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.nucleon.api.util.Cooldowns
import kotlin.time.Duration.Companion.seconds

/** Тесты логики кулдаунов на подменённых часах. */
class CooldownsTest {

    @Test
    fun `первый вызов проходит, повторный до истечения — нет`() {
        var clock = 0L
        val cooldowns = Cooldowns<String>(now = { clock })

        assertTrue(cooldowns.test("dash", 5.seconds), "первый раз — готово")
        assertFalse(cooldowns.test("dash", 5.seconds), "сразу же — на кулдауне")
        assertTrue(cooldowns.isOnCooldown("dash"))
        assertEquals(5.seconds, cooldowns.remaining("dash"))

        clock = 5_000
        assertTrue(cooldowns.test("dash", 5.seconds), "по истечении — снова готово")
        assertEquals(0.seconds, cooldowns.remaining("другой-ключ"))
    }

    @Test
    fun `reset снимает кулдаун`() {
        var clock = 0L
        val cooldowns = Cooldowns<String>(now = { clock })
        cooldowns.test("skill", 10.seconds)
        cooldowns.reset("skill")
        assertTrue(cooldowns.test("skill", 10.seconds), "после reset снова готово")
    }
}
