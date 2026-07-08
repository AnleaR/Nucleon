package org.nucleon.core

import net.kyori.adventure.text.Component
import net.luckperms.api.LuckPermsProvider
import net.milkbowl.vault.economy.Economy
import org.bukkit.plugin.java.JavaPlugin
import org.nucleon.api.Nucleon
import org.nucleon.api.command.registerCommands
import org.nucleon.api.config.ConfigService
import org.nucleon.api.integration.EconomyService
import org.nucleon.api.integration.HeadService
import org.nucleon.api.integration.PermissionService
import org.nucleon.api.integration.PlaceholderService
import org.nucleon.core.integration.HeadDatabaseServiceImpl
import org.nucleon.core.integration.LuckPermsPermissionService
import org.nucleon.core.integration.PlaceholderApiService
import org.nucleon.core.integration.VaultEconomyService
import org.nucleon.api.config.load
import org.nucleon.api.locale.LocaleService
import org.nucleon.api.item.ItemService
import org.nucleon.api.menu.MenuService
import org.nucleon.api.messaging.MessagingService
import org.nucleon.api.playerdata.PlayerDataService
import org.nucleon.api.scheduler.SchedulerService
import org.nucleon.api.storage.Database
import org.nucleon.api.text.defaultNumberPattern
import org.nucleon.api.storage.StorageService
import org.nucleon.api.text.MessageService
import org.nucleon.core.config.ConfigServiceImpl
import org.nucleon.core.item.ItemServiceImpl
import org.nucleon.core.menu.MenuServiceImpl
import org.nucleon.core.messaging.MessageTransport
import org.nucleon.core.messaging.MessagingServiceImpl
import org.nucleon.core.messaging.ProxyForwardTransport
import org.nucleon.core.messaging.ProxyMessaging
import org.nucleon.core.messaging.RedisTransport
import org.nucleon.core.playerdata.PlayerDataServiceImpl
import org.nucleon.core.scheduler.SchedulerServiceImpl
import org.nucleon.core.storage.StorageServiceImpl
import org.nucleon.core.locale.LocaleServiceImpl
import org.nucleon.api.text.MessageStyles
import org.nucleon.core.text.MessageServiceImpl

/**
 * Точка входа рантайм-плагина Nucleon.
 *
 * На включении поднимает реестр сервисов и регистрирует реализации модулей
 * в Bukkit `ServicesManager` (наружу они видны через фасад [org.nucleon.api.Nucleon]).
 * Пока модулей нет — реестр пуст, плагин просто подтверждает загрузку.
 */
class NucleonCorePlugin : JavaPlugin() {

    private lateinit var services: NucleonServiceRegistry

    // Хранилище данных игроков живёт, только если включено в config.yml.
    private var playerData: PlayerDataServiceImpl? = null
    private var playerDataDatabase: Database? = null

    // Межсерверный обмен живёт, только если режим != OFF.
    private var messaging: MessagingServiceImpl? = null

    /** Поднимает реестр сервисов и регистрирует реализации модулей. */
    override fun onEnable() {
        services = NucleonServiceRegistry(this)

        // Модуль config: типизированные YAML-конфиги.
        val config = ConfigServiceImpl()
        services.register(ConfigService::class.java, config)

        // Общие настройки ядра (нужны раньше — задают локаль/формат чисел).
        val nucleonConfig = config.load(dataFolder.toPath().resolve("config.yml"), NucleonConfig())
        defaultNumberPattern = nucleonConfig.general.numberFormat

        // Модуль locale: резолв локализованных строк по ключу.
        val localeService = LocaleServiceImpl(defaultLocale = nucleonConfig.general.defaultLocale)
        services.register(LocaleService::class.java, localeService)

        // Модуль text: сообщения по ключу (стиль типов — из messages.yml).
        val styles = config.load(dataFolder.toPath().resolve("messages.yml"), MessageStyles())
        val messageService = MessageServiceImpl(localeService, styles, logger)
        services.register(MessageService::class.java, messageService)

        // Модуль item: сборка ItemStack из ItemConfig.
        val itemService = ItemServiceImpl(this)
        services.register(ItemService::class.java, itemService)

        // Модуль menu: меню на InvUI поверх ItemService.
        val menuService = MenuServiceImpl(itemService)
        services.register(MenuService::class.java, menuService)

        // Модуль scheduler: coroutine-планировщик (main/async, таймеры).
        services.register(SchedulerService::class.java, SchedulerServiceImpl(this))

        // Модуль storage: подключения к БД (PostgreSQL / Hikari).
        val storageService = StorageServiceImpl()
        services.register(StorageService::class.java, storageService)

        // Модуль playerdata: глобальное хранилище данных игроков (опционально).
        if (nucleonConfig.playerData.enabled) {
            try {
                val database = storageService.connect(nucleonConfig.playerData.database)
                val service = PlayerDataServiceImpl(this, database)
                service.start()
                services.register(PlayerDataService::class.java, service)
                playerData = service
                playerDataDatabase = database
                logger.info("Хранилище данных игроков включено.")
            } catch (error: Exception) {
                logger.severe("Не удалось поднять хранилище данных игроков: ${error.message}")
            }
        } else {
            logger.info("Хранилище данных игроков выключено (включи в config.yml).")
        }

        // Модуль messaging: межсерверный обмен (OFF / PROXY / REDIS).
        val messagingSettings = nucleonConfig.messaging
        if (messagingSettings.mode != MessagingMode.OFF) {
            try {
                val proxy = ProxyMessaging(this)
                val proxyHandlesData = messagingSettings.mode == MessagingMode.PROXY
                val transport: MessageTransport = if (proxyHandlesData) {
                    ProxyForwardTransport(proxy)
                } else {
                    RedisTransport(messagingSettings.redis, messagingSettings.serverName, logger)
                }
                val service = MessagingServiceImpl(messagingSettings.serverName, proxy, transport, proxyHandlesData)
                service.start()
                services.register(MessagingService::class.java, service)
                messaging = service
                logger.info("Межсерверный обмен включён (режим ${messagingSettings.mode}).")
            } catch (error: Exception) {
                logger.severe("Не удалось поднять межсерверный обмен: ${error.message}")
            }
        } else {
            logger.info("Межсерверный обмен выключен.")
        }

        registerIntegrations()
        registerCoreCommands(config, messageService)

        // Чистка состояния потребителей при их выключении (подписки, меню).
        server.pluginManager.registerEvents(ConsumerLifecycle(menuService) { messaging }, this)

        logger.info(
            "Nucleon v${pluginMeta.version} включён — ядро поднято " +
                "(сервисов зарегистрировано: ${services.count}).",
        )
    }

    /** Подключает опциональные интеграции — только при наличии соответствующего плагина. */
    private fun registerIntegrations() {
        val pluginManager = server.pluginManager

        if (pluginManager.getPlugin("Vault") != null) {
            runCatching {
                val registration = server.servicesManager.getRegistration(Economy::class.java)
                    ?: error("нет провайдера экономики")
                services.register(EconomyService::class.java, VaultEconomyService(registration.provider))
                logger.info("Интеграция Vault подключена.")
            }.onFailure { logger.warning("Vault не подключён: ${it.message}") }
        }

        if (pluginManager.getPlugin("LuckPerms") != null) {
            runCatching {
                services.register(PermissionService::class.java, LuckPermsPermissionService(LuckPermsProvider.get()))
                logger.info("Интеграция LuckPerms подключена.")
            }.onFailure { logger.warning("LuckPerms не подключён: ${it.message}") }
        }

        if (pluginManager.getPlugin("PlaceholderAPI") != null) {
            services.register(PlaceholderService::class.java, PlaceholderApiService())
            logger.info("Интеграция PlaceholderAPI подключена.")
        }

        if (pluginManager.getPlugin("HeadDatabase") != null) {
            runCatching {
                services.register(HeadService::class.java, HeadDatabaseServiceImpl())
                logger.info("Интеграция HeadDatabase подключена.")
            }.onFailure { logger.warning("HeadDatabase не подключён: ${it.message}") }
        }
    }

    /** Команды ядра: `/nucleon info` и `/nucleon reload`. */
    private fun registerCoreCommands(config: ConfigServiceImpl, messageService: MessageServiceImpl) {
        registerCommands {
            command("nucleon") {
                permission("nucleon.admin")
                runs { sender.sendMessage(Component.text("/nucleon info | reload")) }

                literal("info") {
                    runs {
                        sender.sendMessage(
                            Component.text(
                                "Nucleon v${pluginMeta.version} — сервисов: ${services.count}, " +
                                    "Kotlin: ${KotlinVersion.CURRENT}",
                            ),
                        )
                        sender.sendMessage(
                            Component.text(
                                "Интеграции — Vault: ${present(Nucleon.economy())}, " +
                                    "LuckPerms: ${present(Nucleon.permissions())}, " +
                                    "PAPI: ${present(Nucleon.placeholders())}, HDB: ${present(Nucleon.heads())}",
                            ),
                        )
                    }
                }

                literal("reload") {
                    runs {
                        val reloaded = config.load(dataFolder.toPath().resolve("config.yml"), NucleonConfig())
                        defaultNumberPattern = reloaded.general.numberFormat
                        messageService.updateStyles(
                            config.load(dataFolder.toPath().resolve("messages.yml"), MessageStyles()),
                        )
                        sender.sendMessage(Component.text("Nucleon: config.yml и messages.yml перезагружены."))
                    }
                }
            }
        }
    }

    private fun present(service: Any?): String = if (service != null) "да" else "нет"

    /** Сохраняет данные игроков, закрывает БД и снимает регистрации сервисов. */
    override fun onDisable() {
        messaging?.close()
        playerData?.shutdown()
        playerDataDatabase?.close()
        if (::services.isInitialized) {
            services.unregisterAll()
        }
        logger.info("Nucleon выключен.")
    }
}
