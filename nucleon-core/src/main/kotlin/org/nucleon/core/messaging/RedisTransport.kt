package org.nucleon.core.messaging

import org.nucleon.core.RedisSettings
import redis.clients.jedis.JedisPool
import redis.clients.jedis.JedisPoolConfig
import redis.clients.jedis.JedisPubSub
import java.util.concurrent.Executors
import java.util.logging.Logger

/**
 * Транспорт шины данных через Redis pub/sub.
 *
 * Каждый сервер подписан на общий канал `<prefix>:broadcast` и на свой
 * `<prefix>:server:<имя>`. Подписка блокирующая и **самовосстанавливающаяся**:
 * при обрыве соединения переподключается с экспоненциальным backoff.
 * Публикация ([send]/[broadcast]) уходит на отдельный поток, чтобы не блокировать
 * вызывающий (в т.ч. игровой) поток сетевым вызовом.
 */
internal class RedisTransport(
    private val settings: RedisSettings,
    currentServer: String,
    private val logger: Logger,
) : MessageTransport {

    private val broadcastChannel = "${settings.channelPrefix}:broadcast"
    private val ownServerChannel = "${settings.channelPrefix}:server:$currentServer"
    private val pool = JedisPool(
        JedisPoolConfig(),
        settings.host,
        settings.port,
        2000,
        settings.password.ifBlank { null },
    )
    private val publisher = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "nucleon-redis-pub").apply { isDaemon = true }
    }

    @Volatile
    private var running = true
    private var pubSub: JedisPubSub? = null

    private fun serverChannel(server: String) = "${settings.channelPrefix}:server:$server"

    override fun send(server: String, message: String) {
        publisher.execute { publish(serverChannel(server), message) }
    }

    override fun broadcast(message: String) {
        publisher.execute { publish(broadcastChannel, message) }
    }

    private fun publish(channel: String, message: String) {
        try {
            pool.resource.use { it.publish(channel, message) }
        } catch (error: Exception) {
            logger.warning("Redis publish не удался ($channel): ${error.message}")
        }
    }

    override fun start(onReceive: (String) -> Unit) {
        Thread({
            var backoff = 1_000L
            while (running) {
                val listener = object : JedisPubSub() {
                    override fun onMessage(channel: String?, message: String?) {
                        if (message != null) onReceive(message)
                    }
                }
                pubSub = listener
                try {
                    // Блокируется до unsubscribe/обрыва.
                    pool.resource.use { it.subscribe(listener, broadcastChannel, ownServerChannel) }
                    backoff = 1_000L
                } catch (error: Exception) {
                    if (!running) break
                    logger.warning("Redis-подписка оборвалась, переподключение через ${backoff}мс: ${error.message}")
                    Thread.sleep(backoff)
                    backoff = (backoff * 2).coerceAtMost(30_000L)
                }
            }
        }, "nucleon-redis-sub").apply {
            isDaemon = true
            start()
        }
    }

    override fun close() {
        running = false
        runCatching { pubSub?.unsubscribe() }
        publisher.shutdownNow()
        pool.close()
    }
}
