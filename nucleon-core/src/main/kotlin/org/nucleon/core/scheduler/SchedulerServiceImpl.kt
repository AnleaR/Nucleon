package org.nucleon.core.scheduler

import com.github.shynixn.mccoroutine.bukkit.asyncDispatcher
import com.github.shynixn.mccoroutine.bukkit.launch
import com.github.shynixn.mccoroutine.bukkit.minecraftDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import org.bukkit.Location
import org.bukkit.entity.Entity
import org.bukkit.plugin.Plugin
import org.nucleon.api.scheduler.SchedulerService
import kotlin.coroutines.CoroutineContext
import kotlin.time.Duration

/**
 * Реализация [SchedulerService] на MCCoroutine.
 *
 * Диспетчеры и scope берутся у плагина Nucleon; MCCoroutine отменяет scope
 * при выключении плагина, так что «висячих» задач не остаётся.
 */
internal class SchedulerServiceImpl(private val plugin: Plugin) : SchedulerService {

    override fun runMain(block: suspend CoroutineScope.() -> Unit): Job =
        plugin.launch(plugin.minecraftDispatcher, block = block)

    override fun runAsync(block: suspend CoroutineScope.() -> Unit): Job =
        plugin.launch(plugin.asyncDispatcher, block = block)

    override suspend fun <T> onMain(block: suspend CoroutineScope.() -> T): T =
        withContext(plugin.minecraftDispatcher, block)

    override suspend fun <T> onAsync(block: suspend CoroutineScope.() -> T): T =
        withContext(plugin.asyncDispatcher, block)

    override fun repeating(
        period: Duration,
        initialDelay: Duration,
        onMain: Boolean,
        block: suspend CoroutineScope.() -> Unit,
    ): Job = plugin.launch(dispatcher(onMain)) {
        delay(initialDelay)
        while (isActive) {
            block()
            delay(period)
        }
    }

    override fun delayed(
        delay: Duration,
        onMain: Boolean,
        block: suspend CoroutineScope.() -> Unit,
    ): Job = plugin.launch(dispatcher(onMain)) {
        // param `delay` затеняет функцию delay — квалифицируем.
        kotlinx.coroutines.delay(delay)
        block()
    }

    override fun runAt(location: Location, block: () -> Unit) {
        plugin.server.regionScheduler.run(plugin, location) { block() }
    }

    override fun runAt(entity: Entity, block: () -> Unit) {
        entity.scheduler.run(plugin, { block() }, null)
    }

    private fun dispatcher(onMain: Boolean): CoroutineContext =
        if (onMain) plugin.minecraftDispatcher else plugin.asyncDispatcher
}
