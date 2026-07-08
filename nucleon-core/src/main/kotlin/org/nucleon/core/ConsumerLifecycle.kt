package org.nucleon.core

import org.bukkit.event.EventHandler
import org.bukkit.event.Listener
import org.bukkit.event.server.PluginDisableEvent
import org.nucleon.core.menu.MenuServiceImpl
import org.nucleon.core.messaging.MessagingServiceImpl

/**
 * Чистит состояние потребителей при их выключении: снимает подписки/ответчики
 * messaging и закрывает открытые ими меню. Без этого обработчики звали бы код
 * выгруженных классов (утечка classloader'а).
 */
internal class ConsumerLifecycle(
    private val menuService: MenuServiceImpl,
    private val messaging: () -> MessagingServiceImpl?,
) : Listener {

    @EventHandler
    fun onPluginDisable(event: PluginDisableEvent) {
        val plugin = event.plugin
        menuService.cleanup(plugin)
        messaging()?.cleanup(plugin)
    }
}
