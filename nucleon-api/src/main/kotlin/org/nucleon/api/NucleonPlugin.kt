package org.nucleon.api

import org.bukkit.entity.Player
import org.bukkit.event.Listener
import org.bukkit.plugin.java.JavaPlugin
import org.nucleon.api.command.CommandRegistry
import org.nucleon.api.command.registerCommands
import org.nucleon.api.menu.Menu
import org.nucleon.api.menu.MenuTemplate

/**
 * **Опциональный** базовый класс для плагинов-потребителей Nucleon.
 *
 * Обычный `JavaPlugin` тоже полностью работает через фасад [Nucleon] —
 * этот класс лишь добавляет немного сахара: короткое логирование и
 * регистрацию слушателей. Типизированные ссылки на сервисы (`messages` и т.п.)
 * будут добавлены сюда свойствами по мере появления модулей.
 *
 * ```kotlin
 * class MyPlugin : NucleonPlugin() {
 *     override fun onEnable() {
 *         listeners(JoinListener(), ChatListener())
 *         log("MyPlugin включён")
 *     }
 * }
 * ```
 */
abstract class NucleonPlugin : JavaPlugin() {

    /** Зарегистрировать один или несколько слушателей событий на этот плагин. */
    fun listeners(vararg listeners: Listener) {
        val pluginManager = server.pluginManager
        for (listener in listeners) {
            pluginManager.registerEvents(listener, this)
        }
    }

    /** Зарегистрировать команды через DSL (сахар над [registerCommands]). */
    fun commands(block: CommandRegistry.() -> Unit) = registerCommands(block)

    /**
     * Открыть меню у игрока с этим плагином как владельцем — меню закроется
     * автоматически при выключении плагина (в отличие от `template.open(player)`).
     */
    fun openMenu(template: MenuTemplate, player: Player): Menu =
        Nucleon.menus().open(template, player, this)

    // --- Сервисы свойствами (сахар над фасадом [Nucleon]) ---
    // Обязательные сервисы кэшируются через lazy — они стабильны на сессию,
    // и не нужно дёргать ServicesManager на каждый доступ (напр. рендер меню).

    /** Сервис сообщений. */
    val messages by lazy { Nucleon.messages() }

    /** Сервис локализации. */
    val locale by lazy { Nucleon.locale() }

    /** Сервис предметов. */
    val items by lazy { Nucleon.items() }

    /** Сервис меню. */
    val menus by lazy { Nucleon.menus() }

    /** Сервис конфигов. */
    val configs by lazy { Nucleon.config() }

    /** Планировщик. */
    val scheduler by lazy { Nucleon.scheduler() }

    /** Сервис хранилища. */
    val storage by lazy { Nucleon.storage() }

    // Опциональные интеграции — через get(): могут появиться/исчезнуть, кэшировать нельзя.

    /** Экономика (Vault) или `null`, если интеграция не загружена. */
    val economy get() = Nucleon.economy()

    /** Права/группы (LuckPerms) или `null`. */
    val permissions get() = Nucleon.permissions()

    /** Плейсхолдеры (PlaceholderAPI) или `null`. */
    val placeholders get() = Nucleon.placeholders()

    /** Головы (HeadDatabase) или `null`. */
    val heads get() = Nucleon.heads()

    /** info-лог. */
    fun log(message: String) = logger.info(message)

    /** warning-лог. */
    fun warn(message: String) = logger.warning(message)

    /** severe-лог (ошибка). */
    fun error(message: String) = logger.severe(message)
}
