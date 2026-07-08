package org.nucleon.core.text

import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.nucleon.api.text.MessageStyles
import org.nucleon.core.locale.LocaleServiceImpl
import java.util.logging.Logger

/** Проверяет разбор тега-типа, плейсхолдеры и защиту от инъекции — через render(). */
class MessageServiceImplTest {

    private val plain = PlainTextComponentSerializer.plainText()

    private fun service(vararg entries: Pair<String, String>): MessageServiceImpl {
        val locale = LocaleServiceImpl(defaultLocale = "ru")
        locale.mergeBundle("ru", entries.toMap())
        return MessageServiceImpl(locale, MessageStyles(), Logger.getAnonymousLogger())
    }

    @Test
    fun `тег-тип разворачивается в префикс и подставляет плейсхолдер`() {
        val service = service("clan.created" to "<success>Клан <name> создан")

        val text = plain.serialize(service.render("ru", "clan.created", "name" to "Драконы"))

        assertTrue(text.contains("Клан Драконы создан"), "плейсхолдер и тело: $text")
        assertTrue(text.contains("◆"), "префикс типа success должен присутствовать: $text")
    }

    @Test
    fun `плейсхолдер вставляется как текст, MiniMessage из данных не исполняется`() {
        val service = service("greet" to "<info>Привет, <name>")

        // Пользовательское значение содержит MiniMessage — оно НЕ должно интерпретироваться.
        val text = plain.serialize(service.render("ru", "greet", "name" to "<red>Хакер</red>"))

        assertTrue(text.contains("<red>Хакер</red>"), "значение должно остаться литеральным: $text")
    }

    @Test
    fun `неизвестный ключ даёт заметную заглушку`() {
        val service = service()
        val text = plain.serialize(service.render("ru", "no.such.key"))
        assertEquals("!no.such.key", text)
    }

    @Test
    fun `extractType выделяет только известные типы`() {
        val service = service()
        assertEquals("success" to "текст", service.extractType("<success>текст"))
        assertEquals(null to "<unknown>текст", service.extractType("<unknown>текст"))
        assertEquals(null to "просто текст", service.extractType("просто текст"))
    }
}
