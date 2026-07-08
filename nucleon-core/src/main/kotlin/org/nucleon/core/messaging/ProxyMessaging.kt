package org.nucleon.core.messaging

import com.google.common.io.ByteStreams
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeoutOrNull
import org.bukkit.entity.Player
import org.bukkit.plugin.Plugin
import org.bukkit.plugin.messaging.PluginMessageListener
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.time.Duration.Companion.seconds

/**
 * Плагин-мессаджинг через прокси (канал `BungeeCord`, работает на Bungee и
 * Velocity). Отвечает за [connect] (перемещение игрока) и — в режиме PROXY —
 * за пересылку данных подканалом `Forward`.
 *
 * Ограничение: отправка идёт по соединению онлайн-игрока; если игроков нет,
 * сообщение не уходит.
 */
internal class ProxyMessaging(private val plugin: Plugin) : PluginMessageListener {

    private val channel = "BungeeCord"
    private val subChannel = "nucleon"
    private val logger = plugin.logger
    private var onData: ((String) -> Unit)? = null
    private val serversWaiters = CopyOnWriteArrayList<CompletableDeferred<List<String>>>()

    /** Регистрирует каналы и обработчик входящих данных. */
    fun register(onData: (String) -> Unit) {
        this.onData = onData
        val messenger = plugin.server.messenger
        messenger.registerOutgoingPluginChannel(plugin, channel)
        messenger.registerIncomingPluginChannel(plugin, channel, this)
    }

    /** Перемещает игрока на сервер [server]. */
    fun connect(player: Player, server: String) {
        val out = ByteStreams.newDataOutput()
        out.writeUTF("Connect")
        out.writeUTF(server)
        player.sendPluginMessage(plugin, channel, out.toByteArray())
    }

    /** Пересылает [message] цели [target] (`ALL` или имя сервера) подканалом Forward. */
    fun forward(target: String, message: String) {
        val carrier = plugin.server.onlinePlayers.firstOrNull()
        if (carrier == null) {
            logger.warning("Нет онлайн-игроков — межсерверное сообщение не отправлено.")
            return
        }
        val payload = ByteStreams.newDataOutput()
        payload.writeUTF(message)
        val bytes = payload.toByteArray()

        val out = ByteStreams.newDataOutput()
        out.writeUTF("Forward")
        out.writeUTF(target)
        out.writeUTF(subChannel)
        out.writeShort(bytes.size)
        out.write(bytes)
        carrier.sendPluginMessage(plugin, channel, out.toByteArray())
    }

    /** Запрашивает у прокси список серверов сети (подканал GetServers). */
    suspend fun servers(): List<String> {
        val carrier = plugin.server.onlinePlayers.firstOrNull() ?: return emptyList()
        val deferred = CompletableDeferred<List<String>>()
        serversWaiters += deferred
        val out = ByteStreams.newDataOutput()
        out.writeUTF("GetServers")
        carrier.sendPluginMessage(plugin, channel, out.toByteArray())
        return try {
            withTimeoutOrNull(5.seconds) { deferred.await() } ?: emptyList()
        } finally {
            serversWaiters.remove(deferred)
        }
    }

    override fun onPluginMessageReceived(channel: String, player: Player, message: ByteArray) {
        if (channel != this.channel) return
        val input = ByteStreams.newDataInput(message)
        when (input.readUTF()) {
            subChannel -> {
                val length = input.readShort().toInt()
                val data = ByteArray(length)
                input.readFully(data)
                onData?.invoke(ByteStreams.newDataInput(data).readUTF())
            }
            "GetServers" -> {
                val servers = input.readUTF().split(",").map { it.trim() }.filter { it.isNotEmpty() }
                val waiters = serversWaiters.toList()
                serversWaiters.clear()
                waiters.forEach { it.complete(servers) }
            }
        }
    }

    /** Снимает регистрацию каналов. */
    fun unregister() {
        val messenger = plugin.server.messenger
        messenger.unregisterOutgoingPluginChannel(plugin)
        messenger.unregisterIncomingPluginChannel(plugin)
    }
}
