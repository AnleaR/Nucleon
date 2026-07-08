package org.nucleon.api.item

import org.bukkit.Material

/**
 * Мутабельный билдер для DSL [item]. Накапливает поля и в конце собирает
 * immutable [ItemConfig]. Снаружи используется только через [item] { … }.
 */
class ItemBuilder internal constructor(private val material: String) {

    private var name: String? = null
    private val lore = mutableListOf<String>()
    private var amount: Int = 1
    private var model: String? = null
    private val enchants = mutableMapOf<String, Int>()
    private val flags = mutableSetOf<String>()
    private var glow: Boolean = false
    private val potions = mutableListOf<PotionSpec>()
    private val data = mutableMapOf<String, String>()
    private var headTexture: String? = null

    /** Имя предмета (MiniMessage). */
    fun name(value: String) {
        name = value
    }

    /** Добавляет строки лора (MiniMessage). */
    fun lore(vararg lines: String) {
        lore += lines
    }

    /** Добавляет строки лора списком. */
    fun lore(lines: List<String>) {
        lore += lines
    }

    /** Размер стака. */
    fun amount(value: Int) {
        amount = value
    }

    /** Item-модель в виде `namespace:key`. */
    fun model(namespacedKey: String) {
        model = namespacedKey
    }

    /** Добавляет чары по имени (`sharpness`) и уровню. */
    fun enchant(name: String, level: Int) {
        enchants[name] = level
    }

    /** Добавляет флаги предмета по имени [org.bukkit.inventory.ItemFlag]. */
    fun flags(vararg names: String) {
        flags += names
    }

    /** Зачаровательный блеск без видимых чар. */
    fun glow(value: Boolean = true) {
        glow = value
    }

    /** Добавляет эффект зелья. */
    fun potion(type: String, duration: Int, amplifier: Int = 0) {
        potions += PotionSpec(type, duration, amplifier)
    }

    /** Кладёт произвольные строковые данные в PDC. */
    fun data(key: String, value: String) {
        data[key] = value
    }

    /** Делает предмет головой игрока с указанной base64-текстурой. */
    fun head(texture: String) {
        headTexture = texture
    }

    /** Собирает итоговый [ItemConfig]. */
    internal fun build(): ItemConfig = ItemConfig(
        material = material,
        name = name,
        lore = lore.toList(),
        amount = amount,
        model = model,
        enchants = enchants.toMap(),
        flags = flags.toSet(),
        glow = glow,
        potions = potions.toList(),
        data = data.toMap(),
        headTexture = headTexture,
    )
}

/**
 * DSL для описания предмета:
 *
 * ```kotlin
 * val sword = item(Material.DIAMOND_SWORD) {
 *     name("<red>Меч рока")
 *     lore("<gray>Острый", "<gray>Очень острый")
 *     enchant("sharpness", 5)
 *     model("nucleon:doom_sword")
 * }
 * ```
 */
fun item(material: Material, block: ItemBuilder.() -> Unit): ItemConfig =
    ItemBuilder(material.name).apply(block).build()

/** Как [item], но материал задаётся строкой (в т.ч. спец-строкой `hdb-1234`). */
fun item(material: String, block: ItemBuilder.() -> Unit): ItemConfig =
    ItemBuilder(material).apply(block).build()
