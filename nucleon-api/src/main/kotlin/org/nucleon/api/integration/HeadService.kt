package org.nucleon.api.integration

import org.bukkit.inventory.ItemStack

/**
 * Головы из HeadDatabase по id (опциональная интеграция).
 *
 * Регистрируется, только если установлен HeadDatabase; иначе `Nucleon.heads()`
 * вернёт `null`. Используется в т.ч. модулем item для материала `hdb-<id>`.
 */
interface HeadService {

    /** Голова-предмет по HDB-id (или `null`, если id неизвестен). */
    fun head(id: String): ItemStack?

    /** Base64-текстура головы по HDB-id (или `null`). */
    fun texture(id: String): String?
}
