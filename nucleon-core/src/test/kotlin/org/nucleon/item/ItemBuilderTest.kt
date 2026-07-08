package org.nucleon.item

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.nucleon.api.item.ItemConfig
import org.nucleon.api.item.PotionSpec
import org.nucleon.api.item.item

/** Проверяет, что DSL item{} собирает корректный ItemConfig. */
class ItemBuilderTest {

    @Test
    fun `DSL заполняет все поля`() {
        val config = item("DIAMOND_SWORD") {
            name("<red>Меч рока")
            lore("<gray>Острый", "<gray>Очень острый")
            amount(2)
            enchant("sharpness", 5)
            flags("HIDE_ENCHANTS")
            glow()
            model("nucleon:doom_sword")
            potion("SPEED", 200, 1)
            data("owner", "AnleaR")
            head("texture123")
        }

        assertEquals("DIAMOND_SWORD", config.material)
        assertEquals("<red>Меч рока", config.name)
        assertEquals(listOf("<gray>Острый", "<gray>Очень острый"), config.lore)
        assertEquals(2, config.amount)
        assertEquals(mapOf("sharpness" to 5), config.enchants)
        assertEquals(setOf("HIDE_ENCHANTS"), config.flags)
        assertTrue(config.glow)
        assertEquals("nucleon:doom_sword", config.model)
        assertEquals(listOf(PotionSpec("SPEED", 200, 1)), config.potions)
        assertEquals(mapOf("owner" to "AnleaR"), config.data)
        assertEquals("texture123", config.headTexture)
    }

    @Test
    fun `пустой DSL даёт разумные дефолты`() {
        val config = item("STONE") {}
        assertEquals(ItemConfig(material = "STONE"), config)
        assertEquals(1, config.amount)
        assertTrue(config.lore.isEmpty())
    }
}
