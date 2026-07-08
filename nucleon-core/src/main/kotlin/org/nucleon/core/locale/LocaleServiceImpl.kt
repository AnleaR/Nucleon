package org.nucleon.core.locale

import org.bukkit.entity.Player
import org.bukkit.plugin.Plugin
import org.nucleon.api.locale.LocaleService
import org.spongepowered.configurate.ConfigurationNode
import org.spongepowered.configurate.yaml.YamlConfigurationLoader
import java.io.BufferedReader
import java.io.InputStream
import java.io.InputStreamReader
import java.nio.file.Files
import java.nio.file.Path

/**
 * Реализация [LocaleService].
 *
 * Все бандлы всех плагинов сливаются в общую таблицу `локаль → (ключ → текст)`.
 * Ключи глобальны, поэтому плагинам стоит их неймспейсить (`clan.*`, `quests.*`).
 */
internal class LocaleServiceImpl(
    override val defaultLocale: String = "ru",
) : LocaleService {

    /** локаль → (точечный ключ → текст). */
    private val bundles = HashMap<String, MutableMap<String, String>>()

    override fun register(plugin: Plugin, locales: List<String>) {
        val dataFolder = plugin.dataFolder.toPath()
        for (locale in locales) {
            val fileName = "messages_$locale.yml"
            val path = dataFolder.resolve(fileName)

            // Файла нет — засеиваем из ресурсов плагина, если он их поставляет.
            if (Files.notExists(path)) {
                plugin.getResource(fileName)?.use { input ->
                    Files.createDirectories(dataFolder)
                    Files.copy(input, path)
                }
            }
            // Дефолты из ресурса (свежие ключи после апдейта плагина), затем правки
            // админа из файла — они важнее. Так новые ключи не превращаются в "!key".
            plugin.getResource(fileName)?.use { mergeBundle(locale, loadBundleStream(it)) }
            if (Files.exists(path)) {
                mergeBundle(locale, loadBundleFile(path))
            }
        }
    }

    override fun localeOf(player: Player): String =
        player.locale().language.lowercase()

    override fun resolve(locale: String, key: String): String? =
        bundles[locale]?.get(key) ?: bundles[defaultLocale]?.get(key)

    override fun resolve(player: Player, key: String): String? =
        resolve(localeOf(player), key)

    /** Добавляет/перекрывает записи локали (последняя регистрация выигрывает). */
    internal fun mergeBundle(locale: String, entries: Map<String, String>) {
        bundles.getOrPut(locale) { HashMap() }.putAll(entries)
    }

    /** Загружает YAML-бандл из файла и раскладывает вложенные ключи в точечные. */
    internal fun loadBundleFile(path: Path): Map<String, String> {
        val root = YamlConfigurationLoader.builder().path(path).build().load()
        val out = LinkedHashMap<String, String>()
        flatten(prefix = "", node = root, out = out)
        return out
    }

    /** Загружает YAML-бандл из потока (ресурса плагина в jar). */
    internal fun loadBundleStream(input: InputStream): Map<String, String> {
        val root = YamlConfigurationLoader.builder()
            .source { BufferedReader(InputStreamReader(input, Charsets.UTF_8)) }
            .build().load()
        val out = LinkedHashMap<String, String>()
        flatten(prefix = "", node = root, out = out)
        return out
    }

    private fun flatten(prefix: String, node: ConfigurationNode, out: MutableMap<String, String>) {
        when {
            node.isMap -> for ((rawKey, child) in node.childrenMap()) {
                val key = if (prefix.isEmpty()) rawKey.toString() else "$prefix.$rawKey"
                flatten(key, child, out)
            }
            // Список строк (или String[]) → многострочное сообщение (склейка через \n).
            node.isList -> if (prefix.isNotEmpty()) {
                out[prefix] = node.childrenList().mapNotNull { it.string }.joinToString("\n")
            }
            prefix.isNotEmpty() -> node.string?.let { out[prefix] = it }
        }
    }
}
