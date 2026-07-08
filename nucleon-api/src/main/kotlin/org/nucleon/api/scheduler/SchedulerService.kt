package org.nucleon.api.scheduler

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import org.bukkit.Location
import org.bukkit.entity.Entity
import kotlin.time.Duration

/**
 * Coroutine-first планировщик — мост между корутинами и планировщиком Bukkit
 * (под капотом MCCoroutine).
 *
 * Даёт запуск задач на игровом (main) и асинхронном потоках, переключение
 * контекста внутри `suspend`-кода и простые таймеры. Все задачи привязаны к
 * жизненному циклу Nucleon и отменяются при его выключении.
 *
 * Примечание: полная совместимость с Folia пока НЕ заявлена (MCCoroutine-bukkit
 * не работает на Folia, а `paper-plugin.yml` не помечен `folia-supported`).
 * Методы [runAt] используют region-планировщик Paper и корректны на обычном Paper.
 *
 * ```kotlin
 * scheduler.runAsync {
 *     val data = repository.load(id)      // тяжёлое IO
 *     scheduler.onMain { player.sendMessage(data.name) }  // назад в игровой поток
 * }
 * ```
 */
interface SchedulerService {

    /** Запускает [block] на игровом (main) потоке. */
    fun runMain(block: suspend CoroutineScope.() -> Unit): Job

    /** Запускает [block] на асинхронном потоке. */
    fun runAsync(block: suspend CoroutineScope.() -> Unit): Job

    /** Выполняет [block] на игровом потоке и возвращает результат (для `suspend`-кода). */
    suspend fun <T> onMain(block: suspend CoroutineScope.() -> T): T

    /** Выполняет [block] на асинхронном потоке и возвращает результат. */
    suspend fun <T> onAsync(block: suspend CoroutineScope.() -> T): T

    /**
     * Повторяющаяся задача с периодом [period] (и стартовой задержкой [initialDelay]).
     * @param onMain выполнять на игровом потоке (иначе — на асинхронном)
     * @return [Job] для остановки (`job.cancel()`)
     */
    fun repeating(
        period: Duration,
        initialDelay: Duration = Duration.ZERO,
        onMain: Boolean = true,
        block: suspend CoroutineScope.() -> Unit,
    ): Job

    /** Разовая задача с задержкой [delay]. */
    fun delayed(
        delay: Duration,
        onMain: Boolean = true,
        block: suspend CoroutineScope.() -> Unit,
    ): Job

    /**
     * Выполняет [block] через region-планировщик Paper для [location].
     * На обычном Paper — игровой поток; на Folia был бы поток региона.
     */
    fun runAt(location: Location, block: () -> Unit)

    /**
     * Выполняет [block] через планировщик сущности [entity].
     * На обычном Paper — игровой поток; на Folia был бы поток региона сущности.
     */
    fun runAt(entity: Entity, block: () -> Unit)
}
