package org.nucleon.core.messaging

/**
 * Транспорт шины данных через плагин-мессаджинг (подканал Forward).
 *
 * Регистрацию каналов и приём делает [ProxyMessaging] (он же нужен для connect),
 * поэтому здесь [start]/[close] пустые — жизненным циклом владеет сервис.
 */
internal class ProxyForwardTransport(private val proxy: ProxyMessaging) : MessageTransport {

    override fun send(server: String, message: String) = proxy.forward(server, message)

    override fun broadcast(message: String) = proxy.forward("ALL", message)

    override fun start(onReceive: (String) -> Unit) = Unit

    override fun close() = Unit
}
