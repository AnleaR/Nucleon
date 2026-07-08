package org.nucleon.core.messaging

/** Тип конверта: обычное сообщение, запрос или ответ на запрос. */
internal enum class MessageKind { MESSAGE, REQUEST, RESPONSE }

/**
 * Конверт межсерверного сообщения (сериализуется в JSON и передаётся транспортом).
 *
 * @property correlationId уникальный id для сопоставления ответа с запросом
 *           (замена старому матчингу по имени игрока, дававшему гонку)
 */
internal data class MessageEnvelope(
    val sourceServer: String,
    val channel: String,
    val payload: String,
    val correlationId: String? = null,
    val kind: MessageKind = MessageKind.MESSAGE,
)

/**
 * Подключаемый транспорт шины данных: доставка строкового сообщения (JSON-конверта)
 * конкретному серверу или всем. Реализации: плагин-мессаджинг и Redis.
 */
internal interface MessageTransport {

    /** Отправить [message] конкретному серверу [server]. */
    fun send(server: String, message: String)

    /** Отправить [message] всем серверам. */
    fun broadcast(message: String)

    /** Запустить приём: [onReceive] вызывается на каждое входящее сырое сообщение. */
    fun start(onReceive: (String) -> Unit)

    /** Остановить транспорт и освободить ресурсы. */
    fun close()
}
