package org.nucleon.core.messaging

import com.google.gson.Gson
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeoutOrNull
import org.bukkit.entity.Player
import org.bukkit.plugin.Plugin
import org.nucleon.api.messaging.IncomingMessage
import org.nucleon.api.messaging.MessagingService
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.time.Duration

/**
 * Реализация [MessagingService]: перемещение игрока через прокси ([ProxyMessaging])
 * и шина данных через подключаемый [MessageTransport] (Forward или Redis).
 *
 * Данные оборачиваются в [MessageEnvelope] (JSON) с именем сервера-отправителя,
 * что позволяет отфильтровывать собственные broadcast-сообщения.
 */
internal class MessagingServiceImpl(
    override val currentServer: String,
    private val proxyMessaging: ProxyMessaging,
    private val transport: MessageTransport,
    private val proxyHandlesData: Boolean,
) : MessagingService {

    private val gson = Gson()
    private val handlers = ConcurrentHashMap<String, CopyOnWriteArrayList<OwnedHandler>>()
    private val responders = ConcurrentHashMap<String, OwnedResponder>()
    private val pending = ConcurrentHashMap<String, CompletableDeferred<String>>()

    private class OwnedHandler(val plugin: Plugin, val handler: (IncomingMessage) -> Unit)
    private class OwnedResponder(val plugin: Plugin, val handler: (IncomingMessage) -> String)

    /** Регистрирует прокси-каналы и приём данных. */
    fun start() {
        // В режиме PROXY данные приходят через прокси; в REDIS прокси нужен только
        // для connect, а данные слушает redis-транспорт.
        proxyMessaging.register(if (proxyHandlesData) ::onReceive else { _ -> })
        if (!proxyHandlesData) {
            transport.start(::onReceive)
        }
    }

    override fun connect(player: Player, server: String) = proxyMessaging.connect(player, server)

    override fun send(server: String, channel: String, payload: String) =
        transport.send(server, gson.toJson(MessageEnvelope(currentServer, channel, payload)))

    override fun broadcast(channel: String, payload: String) =
        transport.broadcast(gson.toJson(MessageEnvelope(currentServer, channel, payload)))

    override fun subscribe(plugin: Plugin, channel: String, handler: (IncomingMessage) -> Unit) {
        handlers.getOrPut(channel) { CopyOnWriteArrayList() }.add(OwnedHandler(plugin, handler))
    }

    override fun respond(plugin: Plugin, channel: String, handler: (IncomingMessage) -> String) {
        responders[channel] = OwnedResponder(plugin, handler)
    }

    /** Снимает все подписки/ответчики выключаемого плагина. */
    fun cleanup(plugin: Plugin) {
        handlers.values.forEach { list -> list.removeIf { it.plugin == plugin } }
        responders.entries.removeIf { it.value.plugin == plugin }
    }

    override suspend fun request(server: String, channel: String, payload: String, timeout: Duration): String? {
        val correlationId = UUID.randomUUID().toString()
        val deferred = CompletableDeferred<String>()
        pending[correlationId] = deferred
        transport.send(
            server,
            gson.toJson(MessageEnvelope(currentServer, channel, payload, correlationId, MessageKind.REQUEST)),
        )
        return try {
            withTimeoutOrNull(timeout) { deferred.await() }
        } finally {
            pending.remove(correlationId)
        }
    }

    override suspend fun servers(): List<String> = proxyMessaging.servers()

    private fun onReceive(json: String) {
        val envelope = runCatching { gson.fromJson(json, MessageEnvelope::class.java) }.getOrNull() ?: return
        when (envelope.kind) {
            MessageKind.MESSAGE -> {
                if (envelope.sourceServer == currentServer) return // не слушаем собственные
                handlers[envelope.channel]?.forEach {
                    it.handler(IncomingMessage(envelope.sourceServer, envelope.channel, envelope.payload))
                }
            }
            MessageKind.REQUEST -> {
                val responder = responders[envelope.channel] ?: return
                val answer = responder.handler(IncomingMessage(envelope.sourceServer, envelope.channel, envelope.payload))
                transport.send(
                    envelope.sourceServer,
                    gson.toJson(MessageEnvelope(currentServer, envelope.channel, answer, envelope.correlationId, MessageKind.RESPONSE)),
                )
            }
            MessageKind.RESPONSE -> envelope.correlationId?.let { pending.remove(it)?.complete(envelope.payload) }
        }
    }

    /** Останавливает транспорт и снимает регистрацию прокси-каналов. */
    fun close() {
        transport.close()
        proxyMessaging.unregister()
    }
}
