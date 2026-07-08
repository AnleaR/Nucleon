package org.nucleon.api.integration

import org.bukkit.OfflinePlayer
import org.bukkit.entity.Player

/**
 * Права и группы через LuckPerms (опциональная интеграция) — **урезанный**
 * набор: проверка права, primary-группа, список групп, префикс/суффикс,
 * добавление/удаление группы. Экзотику (вроде «максимального права по числу»)
 * сознательно не тащим.
 *
 * Регистрируется, только если установлен LuckPerms; иначе `Nucleon.permissions()`
 * вернёт `null`.
 */
interface PermissionService {

    /** Есть ли у игрока право [permission]. */
    fun has(player: Player, permission: String): Boolean

    /** Основная группа игрока. */
    fun primaryGroup(player: Player): String

    /** Все группы игрока. */
    fun groups(player: Player): Set<String>

    /** Префикс игрока (или `null`). */
    fun prefix(player: Player): String?

    /** Суффикс игрока (или `null`). */
    fun suffix(player: Player): String?

    /** Добавляет игрока в группу (работает и для оффлайн). */
    suspend fun addGroup(player: OfflinePlayer, group: String)

    /** Убирает игрока из группы (работает и для оффлайн). */
    suspend fun removeGroup(player: OfflinePlayer, group: String)
}
