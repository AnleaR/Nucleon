package org.nucleon.api.storage

import org.spongepowered.configurate.objectmapping.ConfigSerializable

/**
 * Реквизиты подключения к БД. Кладётся в конфиг плагина (`@ConfigSerializable`).
 *
 * @property host хост сервера БД
 * @property port порт
 * @property database имя базы
 * @property user пользователь
 * @property password пароль
 * @property maxPoolSize максимальный размер пула соединений Hikari
 */
@ConfigSerializable
data class DatabaseCredentials(
    val host: String = "127.0.0.1",
    val port: Int = 5432,
    val database: String = "nucleon",
    val user: String = "postgres",
    val password: String = "postgres",
    val maxPoolSize: Int = 10,
)

/**
 * Фабрика подключений к БД. Каждый плагин открывает своё подключение со своими
 * [DatabaseCredentials] и закрывает его на выключении (`database.close()`).
 */
interface StorageService {

    /**
     * Открывает пул соединений PostgreSQL по [credentials] и возвращает [Database].
     * Владелец обязан закрыть его при выключении.
     */
    fun connect(credentials: DatabaseCredentials): Database
}
