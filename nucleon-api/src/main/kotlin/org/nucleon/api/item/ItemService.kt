package org.nucleon.api.item

import org.bukkit.inventory.ItemStack
import org.nucleon.api.Nucleon

/**
 * Материализует декларативный [ItemConfig] в живой Bukkit [ItemStack]:
 * разбирает материал/имя/лор (MiniMessage)/модель/чары/флаги/зелья/PDC и
 * головы игроков по текстуре.
 */
interface ItemService {

    /** Собирает [ItemStack] из [config]. */
    fun build(config: ItemConfig): ItemStack
}

/** Сахар: `itemConfig.toItemStack()` вместо `Nucleon.items().build(itemConfig)`. */
fun ItemConfig.toItemStack(): ItemStack = Nucleon.items().build(this)
