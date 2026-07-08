package org.nucleon.api.event

import org.bukkit.event.Event
import org.bukkit.event.EventPriority
import org.bukkit.event.Listener
import org.bukkit.plugin.Plugin
import org.nucleon.api.Nucleon

/**
 * Подписка на событие через DSL — без создания класса-слушателя:
 *
 * ```kotlin
 * listen<PlayerJoinEvent> { event -> event.player.send("welcome") }
 * listen<BlockBreakEvent>(priority = EventPriority.MONITOR, ignoreCancelled = true) { ... }
 * ```
 *
 * Слушатель регистрируется на этот плагин и **автоматически снимается** при его
 * выключении (Bukkit сам чистит хендлеры плагина). Обработчик выполняется на
 * игровом потоке синхронно с событием — можно отменять/менять событие.
 */
inline fun <reified T : Event> Plugin.listen(
    priority: EventPriority = EventPriority.NORMAL,
    ignoreCancelled: Boolean = false,
    crossinline handler: (T) -> Unit,
) {
    server.pluginManager.registerEvent(
        T::class.java,
        object : Listener {},
        priority,
        { _, event -> if (T::class.java.isInstance(event)) handler(event as T) },
        this,
        ignoreCancelled,
    )
}

/**
 * Как [listen], но обработчик — `suspend`, и запускается на игровом потоке через
 * планировщик Nucleon. Подходит для тяжёлой логики (БД и т.п.), но выполняется
 * **после** события — отменить/изменить само событие уже нельзя.
 *
 * ```kotlin
 * listenSuspend<PlayerJoinEvent> { event ->
 *     val profile = repository.load(event.player.uniqueId)   // suspend IO
 *     event.player.send("welcome.back", "name" to profile.name)
 * }
 * ```
 */
inline fun <reified T : Event> Plugin.listenSuspend(
    priority: EventPriority = EventPriority.NORMAL,
    ignoreCancelled: Boolean = false,
    crossinline handler: suspend (T) -> Unit,
) {
    listen<T>(priority, ignoreCancelled) { event ->
        Nucleon.scheduler().runMain { handler(event) }
    }
}
