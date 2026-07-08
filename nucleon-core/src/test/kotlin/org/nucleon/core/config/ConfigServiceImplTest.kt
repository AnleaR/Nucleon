package org.nucleon.core.config

import org.nucleon.api.util.SimpleLocation
import org.spongepowered.configurate.objectmapping.ConfigSerializable
import org.spongepowered.configurate.objectmapping.meta.Comment
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path

/** Пример конфига-потребителя: обычный data class с дефолтами и комментарием. */
@ConfigSerializable
data class SampleConfig(
    @Comment("Хост базы данных")
    val host: String = "localhost",
    val port: Int = 5432,
    val spawn: SimpleLocation = SimpleLocation("world", 1.5, 64.0, 2.5, 90f, 0f),
)

/** Проверяет реальный round-trip config-модуля без запущенного сервера. */
class ConfigServiceImplTest {

    private val service = ConfigServiceImpl()

    @Test
    fun `создаёт файл с дефолтами, сохраняет комментарии и раскладывает SimpleLocation`(
        @TempDir dir: Path,
    ) {
        val path = dir.resolve("sample.yml")

        val loaded = service.load(path, SampleConfig::class.java, SampleConfig())
        assertEquals(SampleConfig(), loaded, "дефолты должны вернуться как есть")

        val text = Files.readString(path)
        assertTrue(text.contains("host"), "поля конфига должны попасть в YAML:\n$text")
        assertTrue(text.contains("world"), "SimpleLocation должен раскладываться на поля:\n$text")
        // Комментарии дописывает YamlCommentWriter (Configurate 4.2.0 сам не пишет).
        assertTrue(text.contains("# Хост базы данных"), "комментарий @Comment должен попасть в YAML:\n$text")
    }

    @Test
    fun `сохранённые изменения читаются обратно`(@TempDir dir: Path) {
        val path = dir.resolve("sample.yml")

        val changed = SampleConfig(
            host = "db.internal",
            port = 6543,
            spawn = SimpleLocation("nether", 10.0, 20.0, 30.0),
        )
        service.save(path, changed)

        val reloaded = service.load(path, SampleConfig::class.java, SampleConfig())
        assertEquals(changed, reloaded, "то, что сохранили, должно прочитаться идентично")
    }
}
