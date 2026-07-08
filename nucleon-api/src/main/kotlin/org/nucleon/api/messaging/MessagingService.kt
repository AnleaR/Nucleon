package org.nucleon.api.messaging

import org.bukkit.entity.Player
import org.bukkit.plugin.Plugin
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/**
 * Входящее межсерверное сообщение.
 *
 * @property sourceServer имя сервера-отправителя
 * @property channel логический канал сообщения
 * @property payload полезная нагрузка (строка; консюмер сериализует как нужно)
 */
data class IncomingMessage(
    val sourceServer: String,
    val channel: String,
    val payload: String,
)

/**
 * Межсерверный обмен и работа с прокси.
 *
 * Режим (`OFF` / `PROXY` / `REDIS`) задаётся в конфиге Nucleon; при `OFF`
 * сервис не регистрируется. Транспорт данных подключаемый (плагин-мессаджинг
 * или Redis), но перемещение игрока ([connect]) всегда идёт через прокси.
 *
 * **Поток обработчиков:** [subscribe]/[respond] вызываются на потоке приёма —
 * в режиме PROXY это игровой поток, в режиме REDIS это демон-поток Redis.
 * Если из обработчика трогаете Bukkit API, оборачивайте в
 * `Nucleon.scheduler().runMain { ... }`.
 *
 * ```kotlin
 * messaging.subscribe("clan-sync") { msg -> applySync(msg.payload) }
 * messaging.broadcast("clan-sync", json)
 * messaging.connect(player, "lobby")
 * ```
 */
interface MessagingService {

    /** Имя этого сервера в сети (из конфига). */
    val currentServer: String

    /** Перемещает [player] на сервер [server] через прокси. */
    fun connect(player: Player, server: String)

    /** Отправляет [payload] в канал [channel] конкретному серверу [server]. */
    fun send(server: String, channel: String, payload: String)

    /** Отправляет [payload] в канал [channel] всем серверам сети. */
    fun broadcast(channel: String, payload: String)

    /**
     * Подписывается на канал [channel] от имени [plugin]. [handler] вызывается на
     * каждое входящее сообщение (свои — отфильтровываются). Подписка автоматически
     * снимается при выключении [plugin] (без утечки и вызовов в выгруженные классы).
     */
    fun subscribe(plugin: Plugin, channel: String, handler: (IncomingMessage) -> Unit)

    /**
     * Отправляет запрос серверу [server] по каналу [channel] и ждёт ответ.
     *
     * Ответ сопоставляется с запросом по уникальному **correlation ID**
     * (а не по имени игрока, как в старом коде — это убирает гонку).
     * Возвращает `null` при таймауте.
     */
    suspend fun request(
        server: String,
        channel: String,
        payload: String,
        timeout: Duration = 5.seconds,
    ): String?

    /**
     * Регистрирует обработчик запросов канала [channel]: получает входящий
     * запрос и возвращает строку-ответ, которая уедет обратно отправителю.
     * Снимается при выключении [plugin].
     */
    fun respond(plugin: Plugin, channel: String, handler: (IncomingMessage) -> String)

    /** Список серверов сети (запрос к прокси); пусто при таймауте/без прокси. */
    suspend fun servers(): List<String>
}
