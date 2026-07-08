package org.nucleon.api.util

import java.util.concurrent.ConcurrentHashMap
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

/**
 * Кулдауны по произвольному ключу [K] (например `UUID` игрока или пара
 * «игрок+действие»). Потокобезопасно, без Bukkit.
 *
 * ```kotlin
 * val abilityCooldown = Cooldowns<UUID>()
 * if (abilityCooldown.test(player.uniqueId, 5.seconds)) {
 *     castAbility(player)
 * } else {
 *     player.send("cooldown.wait", "time" to formatDuration(abilityCooldown.remaining(player.uniqueId).inWholeSeconds))
 * }
 * ```
 *
 * @param now источник времени (для тестов можно подменить)
 */
class Cooldowns<K>(private val now: () -> Long = System::currentTimeMillis) {

    private val expiry = ConcurrentHashMap<K, Long>()

    /**
     * Если для [key] кулдаун прошёл — запускает новый на [duration] и возвращает
     * `true` (можно действовать); иначе возвращает `false` (ещё ждать).
     */
    fun test(key: K, duration: Duration): Boolean {
        val moment = now()
        // Опортунистическая чистка, чтобы истёкшие записи не копились вечно.
        if (expiry.size > PURGE_THRESHOLD) expiry.values.removeIf { it <= moment }
        val until = expiry[key]
        if (until != null && moment < until) return false
        expiry[key] = moment + duration.inWholeMilliseconds
        return true
    }

    /** На кулдауне ли [key] прямо сейчас. */
    fun isOnCooldown(key: K): Boolean {
        val until = expiry[key] ?: return false
        return now() < until
    }

    /** Сколько осталось ждать для [key] (или [Duration.ZERO], если готово). */
    fun remaining(key: K): Duration {
        val left = (expiry[key] ?: return Duration.ZERO) - now()
        return if (left > 0) left.milliseconds else Duration.ZERO
    }

    /** Сбрасывает кулдаун для [key]. */
    fun reset(key: K) {
        expiry.remove(key)
    }

    /** Убирает все истёкшие записи. */
    fun purgeExpired() {
        val moment = now()
        expiry.values.removeIf { it <= moment }
    }

    private companion object {
        const val PURGE_THRESHOLD = 1000
    }
}
