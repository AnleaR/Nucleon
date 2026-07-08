package org.nucleon.api.item

import org.spongepowered.configurate.objectmapping.ConfigSerializable

/**
 * Эффект зелья в декларативном виде (строкой), для зелий/наконечников стрел.
 *
 * @property type имя [org.bukkit.potion.PotionEffectType] (`SPEED`, `REGENERATION`, …)
 * @property duration длительность в тиках
 * @property amplifier уровень эффекта (0 = I)
 */
@ConfigSerializable
data class PotionSpec(
    val type: String,
    val duration: Int,
    val amplifier: Int = 0,
)

/**
 * **Декларативное** описание предмета — immutable `data class` с дефолтами
 * (вместо старых ~15 конструкторов). Не зависит от рантайма Bukkit: всё
 * хранится строками, поэтому `ItemConfig` кладётся в YAML и переиспользуется
 * в меню.
 *
 * Материализация в `ItemStack` — задача `ItemService` (модуль item, ядро).
 * Собирать удобнее через DSL [item].
 *
 * @property material имя [org.bukkit.Material] (`DIAMOND_SWORD`) или спец-строка
 *           (`hdb-1234` — голова из HeadDatabase, если плагин установлен)
 * @property name имя предмета в MiniMessage (null — без переопределения)
 * @property lore строки лора в MiniMessage
 * @property amount размер стака
 * @property model item-модель в виде `namespace:key` (data-driven, не числовой CMD)
 * @property enchants чары по имени (`sharpness`) → уровень
 * @property flags имена [org.bukkit.inventory.ItemFlag] (`HIDE_ENCHANTS`)
 * @property glow зачаровательный блеск без видимых чар
 * @property potions эффекты зелья
 * @property data произвольные строковые данные в PDC (под ключами Nucleon)
 * @property headTexture base64-текстура для головы игрока (null — не голова)
 */
@ConfigSerializable
data class ItemConfig(
    val material: String,
    val name: String? = null,
    val lore: List<String> = emptyList(),
    val amount: Int = 1,
    val model: String? = null,
    val enchants: Map<String, Int> = emptyMap(),
    val flags: Set<String> = emptySet(),
    val glow: Boolean = false,
    val potions: List<PotionSpec> = emptyList(),
    val data: Map<String, String> = emptyMap(),
    val headTexture: String? = null,
)
