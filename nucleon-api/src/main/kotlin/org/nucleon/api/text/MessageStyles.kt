package org.nucleon.api.text

import org.spongepowered.configurate.objectmapping.ConfigSerializable

/**
 * Звук, проигрываемый при отправке сообщения определённого типа.
 *
 * @property name namespaced-ключ звука (`entity.villager.yes`); пусто — без звука
 * @property volume громкость
 * @property pitch высота тона
 */
@ConfigSerializable
data class SoundStyle(
    val name: String = "",
    val volume: Float = 0.7f,
    val pitch: Float = 1.0f,
)

/**
 * Оформление одного типа сообщений: префикс, базовый цвет тела и звук.
 * Всё в формате MiniMessage.
 *
 * @property prefix MiniMessage-префикс перед текстом (со своими цветами)
 * @property color базовый цвет тела (MiniMessage-тег, напр. `<red>`)
 * @property sound звук при отправке
 */
@ConfigSerializable
data class MessageType(
    val prefix: String = "",
    val color: String = "",
    val sound: SoundStyle = SoundStyle(),
)

/**
 * Стиль сообщений: вид каждого тега-типа. Глобальный набор ядро грузит из
 * `messages.yml`; плагин может задать **свой** через
 * [org.nucleon.api.text.MessageService.withStyles] — он подействует только на
 * сообщения, отправленные через полученный сервис, не затрагивая другие плагины.
 */
@ConfigSerializable
data class MessageStyles(
    val success: MessageType = MessageType("<#ffc44f>[<#5eff79>◆<#ffc44f>] ", "<#ffee96>", SoundStyle("entity.villager.yes")),
    val error: MessageType = MessageType("<dark_gray>[<dark_red>☠<dark_gray>] ", "<red>", SoundStyle("item.shield.break")),
    val info: MessageType = MessageType("<#ffc44f>[<#ffebc2>ℹ<#ffc44f>] ", "<#ff91fb>", SoundStyle("entity.cat.ambient")),
    val usage: MessageType = MessageType("<#ffc44f>[<#ffebc2>!<#ffc44f>] <#ff91fb>/", "<#ff91fb>", SoundStyle("entity.villager.trade")),
    val cooldown: MessageType = MessageType("<red>[<#ffc44f>⌚<red>] ", "<#ffebc2>", SoundStyle("entity.villager.hurt")),
    val alert: MessageType = MessageType("<#ffc44f>[<#ff4d4d>‼<#ffc44f>] ", "<#ff5757>", SoundStyle("entity.ender_dragon.hurt")),
    val command: MessageType = MessageType("<#ffc44f>[<#ffebc2>⚡<#ffc44f>] ", "<#82f7ff>", SoundStyle("entity.experience_orb.pickup")),
) {

    /**
     * Стиль по имени тега-типа (`success`, `error`, …), либо `null`,
     * если такого типа нет (тогда сообщение считается «простым»).
     */
    fun byTag(tag: String): MessageType? = when (tag) {
        "success" -> success
        "error" -> error
        "info" -> info
        "usage" -> usage
        "cooldown" -> cooldown
        "alert" -> alert
        "command" -> command
        else -> null
    }
}
