package org.nucleon.core.text

import net.kyori.adventure.key.Key
import net.kyori.adventure.sound.Sound
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.minimessage.MiniMessage
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver
import org.bukkit.command.CommandSender
import org.bukkit.entity.Player
import org.nucleon.api.locale.LocaleService
import org.nucleon.api.text.MessageService
import org.nucleon.api.text.MessageStyles
import org.nucleon.api.text.MessageType
import org.nucleon.api.text.SoundStyle
import java.util.logging.Logger

/**
 * Реализация [MessageService]: резолвит текст через [LocaleService],
 * разворачивает тег-тип в стиль из [MessageStyles], подставляет плейсхолдеры
 * и парсит MiniMessage.
 */
internal class MessageServiceImpl(
    private val locale: LocaleService,
    private var styles: MessageStyles,
    private val logger: Logger,
) : MessageService {

    /** Перечитать стиль сообщений (для `/nucleon reload`). */
    fun updateStyles(newStyles: MessageStyles) {
        styles = newStyles
    }

    private val miniMessage = MiniMessage.miniMessage()

    override fun send(recipient: CommandSender, key: String, vararg placeholders: Pair<String, Any>) {
        val localeTag = if (recipient is Player) locale.localeOf(recipient) else locale.defaultLocale
        val raw = locale.resolve(localeTag, key)
        if (raw == null) {
            logger.warning("Нет перевода для ключа '$key' (локаль '$localeTag')")
            recipient.sendMessage(Component.text("!$key"))
            return
        }

        val (typeTag, body) = extractType(raw)
        val style = typeTag?.let { styles.byTag(it) }
        recipient.sendMessage(buildComponent(style, body, placeholders))

        if (recipient is Player && style != null) {
            playSound(recipient, style.sound)
        }
    }

    override fun render(locale: String, key: String, vararg placeholders: Pair<String, Any>): Component {
        val raw = this.locale.resolve(locale, key) ?: return Component.text("!$key")
        val (typeTag, body) = extractType(raw)
        val style = typeTag?.let { styles.byTag(it) }
        return buildComponent(style, body, placeholders)
    }

    override fun withStyles(styles: MessageStyles): MessageService =
        MessageServiceImpl(locale, styles, logger)

    /** Собирает финальный компонент: префикс + цвет + тело, с плейсхолдерами. */
    private fun buildComponent(
        style: MessageType?,
        body: String,
        placeholders: Array<out Pair<String, Any>>,
    ): Component {
        val full = (style?.prefix ?: "") + (style?.color ?: "") + body
        return miniMessage.deserialize(full, placeholderResolver(placeholders))
    }

    /** Плейсхолдеры как ТЕКСТ (unparsed) — без интерпретации MiniMessage. */
    private fun placeholderResolver(placeholders: Array<out Pair<String, Any>>): TagResolver {
        if (placeholders.isEmpty()) return TagResolver.empty()
        val builder = TagResolver.builder()
        for ((name, value) in placeholders) {
            builder.resolver(Placeholder.unparsed(name, value.toString()))
        }
        return builder.build()
    }

    /** Проигрывает звук стиля игроку (если задан). */
    private fun playSound(player: Player, sound: SoundStyle) {
        if (sound.name.isBlank()) return
        player.playSound(
            Sound.sound(Key.key(sound.name), Sound.Source.MASTER, sound.volume, sound.pitch),
        )
    }

    /**
     * Выделяет ведущий тег-тип из текста.
     * @return пара `(тип или null, оставшийся текст)`; тип возвращается только
     *         если он известен [MessageStyles], иначе текст остаётся целиком.
     */
    internal fun extractType(text: String): Pair<String?, String> {
        if (!text.startsWith("<")) return null to text
        val close = text.indexOf('>')
        if (close <= 0) return null to text
        val tag = text.substring(1, close)
        return if (styles.byTag(tag) != null) tag to text.substring(close + 1) else null to text
    }
}
