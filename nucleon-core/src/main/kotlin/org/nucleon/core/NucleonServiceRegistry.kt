package org.nucleon.core

import org.bukkit.plugin.Plugin
import org.bukkit.plugin.ServicePriority

/**
 * Регистрирует реализации сервисов Nucleon в Bukkit `ServicesManager`
 * под их API-интерфейсами. Обратная сторона фасада [org.nucleon.api.Nucleon]:
 * фасад достаёт (`load`), реестр кладёт (`register`).
 *
 * Внутренний класс ядра — потребители его не видят.
 */
internal class NucleonServiceRegistry(private val plugin: Plugin) {

    private val servicesManager = plugin.server.servicesManager
    private val registered = mutableListOf<Class<*>>()

    /** Зарегистрировать реализацию [implementation] под интерфейсом [serviceInterface]. */
    fun <T : Any> register(serviceInterface: Class<T>, implementation: T) {
        servicesManager.register(serviceInterface, implementation, plugin, ServicePriority.Normal)
        registered += serviceInterface
    }

    /** Снять все регистрации этого плагина (вызывается на выключении). */
    fun unregisterAll() {
        servicesManager.unregisterAll(plugin)
        registered.clear()
    }

    /** Сколько сервисов сейчас зарегистрировано. */
    val count: Int get() = registered.size
}
