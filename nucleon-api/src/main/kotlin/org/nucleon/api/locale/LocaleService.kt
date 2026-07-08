package org.nucleon.api.locale

import org.bukkit.entity.Player
import org.bukkit.plugin.Plugin

/**
 * Резолв локализованных строк по ключу.
 *
 * Каждый плагин-потребитель регистрирует свои бандлы `messages_<locale>.yml`
 * (например `messages_ru.yml`, `messages_en.yml`). Ключи могут быть вложенными
 * в YAML и адресуются через точку:
 *
 * ```yaml
 * clan:
 *   created: "<success>Клан <name> создан"   # ключ clan.created
 * ```
 *
 * Локаль игрока берётся из `player.locale()`; если для неё нет перевода —
 * идём в [defaultLocale] (по умолчанию `ru`), а если и там нет — `null`
 * (вызывающая сторона решает, что показать).
 *
 * Сам этот сервис только достаёт сырой текст по ключу; разворачивание
 * тегов-типов, плейсхолдеры и отправку берёт на себя `MessageService`.
 */
interface LocaleService {

    /** Локаль по умолчанию (фолбэк), обычно `ru`. */
    val defaultLocale: String

    /**
     * Регистрирует бандлы плагина. Для каждой локали из [locales] файл
     * `messages_<locale>.yml` при отсутствии копируется из ресурсов плагина
     * в его папку данных, затем загружается.
     *
     * @param plugin плагин-владелец бандлов (даёт папку данных и ресурсы)
     * @param locales список локалей, которые поставляет плагин (напр. `["ru", "en"]`)
     */
    fun register(plugin: Plugin, locales: List<String>)

    /** Локаль игрока в виде языкового кода (`ru`, `en`, …) из `player.locale()`. */
    fun localeOf(player: Player): String

    /**
     * Сырой текст по [key] для локали [locale] с фолбэком на [defaultLocale].
     * `null`, если ключа нет ни там, ни там.
     */
    fun resolve(locale: String, key: String): String?

    /** Как [resolve], но локаль берётся из игрока ([localeOf]). */
    fun resolve(player: Player, key: String): String?
}
