package org.nucleon.api.integration

import org.bukkit.entity.Player

/**
 * Плейсхолдеры через PlaceholderAPI (опциональная интеграция).
 *
 * Регистрируется, только если установлен PlaceholderAPI; иначе
 * `Nucleon.placeholders()` вернёт `null`.
 */
interface PlaceholderService {

    /** Раскрывает плейсхолдеры PAPI в [text] для [player]. */
    fun apply(player: Player, text: String): String
}
