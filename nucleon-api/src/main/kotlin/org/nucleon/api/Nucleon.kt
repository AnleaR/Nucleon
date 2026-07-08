package org.nucleon.api

import org.bukkit.Bukkit
import org.nucleon.api.config.ConfigService
import org.nucleon.api.item.ItemService
import org.nucleon.api.locale.LocaleService
import org.bukkit.entity.Player
import org.nucleon.api.integration.EconomyService
import org.nucleon.api.integration.HeadService
import org.nucleon.api.integration.PermissionService
import org.nucleon.api.integration.PlaceholderService
import org.nucleon.api.menu.MenuService
import org.nucleon.api.messaging.MessagingService
import org.nucleon.api.playerdata.DataContainer
import org.nucleon.api.playerdata.PlayerDataService
import org.nucleon.api.scheduler.SchedulerService
import org.nucleon.api.storage.StorageService
import org.nucleon.api.text.MessageService

/**
 * Точка входа в Nucleon — тонкий типобезопасный фасад.
 *
 * Сам ничего не реализует: достаёт зарегистрированные реализации сервисов
 * из Bukkit [org.bukkit.plugin.ServicesManager]. Так вызовы у потребителя
 * остаются короткими (`Nucleon.messages()...`), а проводка (кто во что
 * реализован) прячется в `nucleon-core` и остаётся подменяемой/тестируемой.
 *
 * По мере появления модулей здесь будут добавляться типизированные аксессоры,
 * например `fun messages(): MessageService = service(MessageService::class.java)`.
 */
object Nucleon {

    /** Версия фреймворка. */
    const val VERSION: String = "0.1.0"

    /**
     * Достаёт зарегистрированный сервис Nucleon по его API-интерфейсу.
     *
     * Бросает [IllegalStateException] с понятным текстом, если сервис не найден —
     * почти всегда это значит, что плагин Nucleon не включён или не указан в
     * `depend` вашего `paper-plugin.yml`.
     */
    fun <T : Any> service(serviceInterface: Class<T>): T =
        Bukkit.getServicesManager().load(serviceInterface)
            ?: error(
                "Сервис '${serviceInterface.name}' не зарегистрирован в Nucleon. " +
                    "Проверь, что плагин Nucleon включён и указан в 'depend' твоего paper-plugin.yml.",
            )

    /** Сервис типизированных конфигов (YAML на Configurate, с комментариями). */
    fun config(): ConfigService = service(ConfigService::class.java)

    /** Сервис локализации: резолв строк по ключу с учётом локали игрока. */
    fun locale(): LocaleService = service(LocaleService::class.java)

    /** Сервис сообщений: отправка локализованного текста по ключу (тип — тегом). */
    fun messages(): MessageService = service(MessageService::class.java)

    /** Сервис предметов: сборка ItemStack из ItemConfig. */
    fun items(): ItemService = service(ItemService::class.java)

    /** Сервис меню: открытие меню по шаблону, refresh/close по имени. */
    fun menus(): MenuService = service(MenuService::class.java)

    /** Сервис хранилища: подключение к БД (PostgreSQL) через пул Hikari. */
    fun storage(): StorageService = service(StorageService::class.java)

    /** Coroutine-планировщик: задачи на main/async, таймеры. */
    fun scheduler(): SchedulerService = service(SchedulerService::class.java)

    /** Межсерверный обмен и работа с прокси (если включено в конфиге Nucleon). */
    fun messaging(): MessagingService = service(MessagingService::class.java)

    /** Глобальное хранилище данных игроков (если включено в конфиге Nucleon). */
    fun playerData(): PlayerDataService = service(PlayerDataService::class.java)

    /** Контейнер данных конкретного игрока (сахар над [playerData]). */
    fun playerData(player: Player): DataContainer = playerData().get(player)

    /**
     * Достаёт опциональный сервис или `null`, если он не зарегистрирован
     * (для интеграций, которые могут отсутствовать).
     */
    fun <T : Any> serviceOrNull(serviceInterface: Class<T>): T? =
        Bukkit.getServicesManager().load(serviceInterface)

    /** Экономика (Vault) или `null`, если интеграция не загружена. */
    fun economy(): EconomyService? = serviceOrNull(EconomyService::class.java)

    /** Права/группы (LuckPerms) или `null`. */
    fun permissions(): PermissionService? = serviceOrNull(PermissionService::class.java)

    /** Плейсхолдеры (PlaceholderAPI) или `null`. */
    fun placeholders(): PlaceholderService? = serviceOrNull(PlaceholderService::class.java)

    /** Головы (HeadDatabase) или `null`. */
    fun heads(): HeadService? = serviceOrNull(HeadService::class.java)
}

/**
 * Reified-сахар: `Nucleon.service<MessageService>()` вместо
 * `Nucleon.service(MessageService::class.java)`.
 */
inline fun <reified T : Any> Nucleon.service(): T = service(T::class.java)
