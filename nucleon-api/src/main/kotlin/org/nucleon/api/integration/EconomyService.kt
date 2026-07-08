package org.nucleon.api.integration

import org.bukkit.OfflinePlayer

/**
 * Экономика через Vault (опциональная интеграция).
 *
 * Регистрируется, только если установлен Vault и есть провайдер экономики;
 * иначе `Nucleon.economy()` вернёт `null`.
 */
interface EconomyService {

    /** Баланс игрока. */
    fun balance(player: OfflinePlayer): Double

    /** Хватает ли у игрока [amount]. */
    fun has(player: OfflinePlayer, amount: Double): Boolean

    /** Начисляет [amount]; `true` при успехе. */
    fun deposit(player: OfflinePlayer, amount: Double): Boolean

    /** Списывает [amount]; `true` при успехе. */
    fun withdraw(player: OfflinePlayer, amount: Double): Boolean

    /** Форматирует сумму по правилам провайдера экономики. */
    fun format(amount: Double): String
}
