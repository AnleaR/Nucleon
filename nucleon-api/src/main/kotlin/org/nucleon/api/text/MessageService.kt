package org.nucleon.api.text

import net.kyori.adventure.text.Component
import org.bukkit.command.CommandSender
import org.nucleon.api.Nucleon

/**
 * Отправка локализованных сообщений по ключу.
 *
 * Тип сообщения задаётся **тегом в начале текста** локали (`<success>`,
 * `<error>`, `<info>`, `<usage>`, `<cooldown>`, `<alert>`, `<command>`) —
 * он разворачивается в префикс + цвет + звук из глобального `messages.yml`.
 * Плейсхолдеры подставляются как **текст** (без интерпретации MiniMessage),
 * что защищает от инъекции форматирования из пользовательских данных.
 *
 * ```kotlin
 * // messages_ru.yml:  clan.created: "<success>Клан <name> создан"
 * player.send("clan.created", "name" to clanName)
 * ```
 */
interface MessageService {

    /**
     * Отправляет сообщение по [key] получателю [recipient].
     *
     * Локаль берётся из игрока (для консоли — локаль по умолчанию), звук
     * проигрывается только игроку. Если перевода нет — шлёт заметную заглушку
     * `!ключ` и пишет предупреждение в лог.
     *
     * @param placeholders пары `имя to значение` для тегов `<имя>` в тексте
     */
    fun send(recipient: CommandSender, key: String, vararg placeholders: Pair<String, Any>)

    /**
     * Рендерит сообщение по [key] в [Component] для локали [locale]
     * без отправки и без звука (удобно для меню, hover'ов, тестов).
     */
    fun render(locale: String, key: String, vararg placeholders: Pair<String, Any>): Component

    /**
     * Возвращает сервис с **другим** стилем сообщений [styles] (свой набор
     * префиксов/цветов/звуков). Затрагивает только сообщения, отправленные
     * через полученный сервис — глобальный стиль и другие плагины не меняются.
     *
     * ```kotlin
     * val myMessages = Nucleon.messages().withStyles(MessageStyles(success = MessageType("<green>» ", "<green>")))
     * myMessages.send(player, "welcome")
     * ```
     */
    fun withStyles(styles: MessageStyles): MessageService
}

/**
 * Короткий вызов: `sender.send("key", "ph" to value)`.
 * Работает и для игрока, и для консоли (`Player` — это `CommandSender`).
 */
fun CommandSender.send(key: String, vararg placeholders: Pair<String, Any>) =
    Nucleon.messages().send(this, key, *placeholders)
