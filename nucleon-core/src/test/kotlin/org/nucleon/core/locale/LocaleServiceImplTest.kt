package org.nucleon.core.locale

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path

/** Проверяет разбор вложенных ключей и фолбэк локали. */
class LocaleServiceImplTest {

    private val service = LocaleServiceImpl(defaultLocale = "ru")

    @Test
    fun `вложенные ключи раскладываются в точечные и резолвятся`(@TempDir dir: Path) {
        val ru = dir.resolve("messages_ru.yml")
        Files.writeString(
            ru,
            """
            clan:
              created: "<success>Клан <name> создан"
              disbanded: "<info>Клан распущен"
            common:
              reload: "<success>Перезагружено"
            """.trimIndent(),
        )

        service.mergeBundle("ru", service.loadBundleFile(ru))

        assertEquals("<success>Клан <name> создан", service.resolve("ru", "clan.created"))
        assertEquals("<info>Клан распущен", service.resolve("ru", "clan.disbanded"))
        assertEquals("<success>Перезагружено", service.resolve("ru", "common.reload"))
        assertNull(service.resolve("ru", "clan.missing"), "неизвестный ключ → null")
    }

    @Test
    fun `отсутствующая локаль откатывается на defaultLocale`(@TempDir dir: Path) {
        val ru = dir.resolve("messages_ru.yml")
        Files.writeString(ru, "greeting: \"привет\"")
        service.mergeBundle("ru", service.loadBundleFile(ru))

        // en не зарегистрирована — падаем в ru
        assertEquals("привет", service.resolve("en", "greeting"))
    }
}
