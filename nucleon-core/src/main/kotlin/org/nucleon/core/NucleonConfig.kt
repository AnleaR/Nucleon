package org.nucleon.core

import org.nucleon.api.storage.DatabaseCredentials
import org.spongepowered.configurate.objectmapping.ConfigSerializable
import org.spongepowered.configurate.objectmapping.meta.Comment

/**
 * Настройки хранилища данных игроков (раздел конфига Nucleon).
 *
 * @property enabled включить глобальное хранилище (требует рабочую БД)
 * @property database реквизиты БД Nucleon для таблицы player_data
 */
@ConfigSerializable
data class PlayerDataSettings(
    @Comment("Включить глобальное хранилище данных игроков (нужна рабочая БД)")
    val enabled: Boolean = false,
    val database: DatabaseCredentials = DatabaseCredentials(),
)

/** Режим межсерверного обмена. */
enum class MessagingMode {
    /** Выключено. */
    OFF,

    /** Плагин-мессаджинг через прокси (Bungee/Velocity). */
    PROXY,

    /** Шина данных через Redis (pub/sub). */
    REDIS,
}

/**
 * Настройки Redis (для режима [MessagingMode.REDIS]).
 *
 * @property host хост Redis
 * @property port порт
 * @property password пароль (пусто — без пароля)
 * @property channelPrefix префикс каналов pub/sub
 */
@ConfigSerializable
data class RedisSettings(
    val host: String = "127.0.0.1",
    val port: Int = 6379,
    val password: String = "",
    val channelPrefix: String = "nucleon",
)

/**
 * Настройки межсерверного обмена (раздел конфига Nucleon).
 *
 * @property mode режим ([MessagingMode.OFF] по умолчанию)
 * @property serverName имя ЭТОГО сервера в сети (как его знает прокси) — нужно
 *           для маршрутизации; задаётся администратором
 * @property redis настройки Redis для режима REDIS
 */
@ConfigSerializable
data class MessagingSettings(
    val mode: MessagingMode = MessagingMode.OFF,
    @Comment("Имя этого сервера в сети (как в прокси). Нужно для адресации сообщений.")
    val serverName: String = "server",
    val redis: RedisSettings = RedisSettings(),
)

/**
 * Общие настройки ядра.
 *
 * @property numberFormat глобальный паттерн форматирования чисел (DecimalFormat)
 * @property defaultLocale локаль по умолчанию (фолбэк) для сообщений
 */
@ConfigSerializable
data class GeneralSettings(
    @Comment("Глобальный формат чисел (пример: 1.234.567,89)")
    val numberFormat: String = "#,##0.##",
    @Comment("Локаль по умолчанию (фолбэк), напр. ru / en")
    val defaultLocale: String = "ru",
)

/**
 * Корневой конфиг ядра Nucleon (`config.yml`).
 *
 * @property general общие настройки
 * @property playerData настройки хранилища данных игроков
 * @property messaging настройки межсерверного обмена
 */
@ConfigSerializable
data class NucleonConfig(
    val general: GeneralSettings = GeneralSettings(),
    val playerData: PlayerDataSettings = PlayerDataSettings(),
    val messaging: MessagingSettings = MessagingSettings(),
)
