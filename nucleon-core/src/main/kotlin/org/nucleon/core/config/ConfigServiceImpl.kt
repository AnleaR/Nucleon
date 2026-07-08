package org.nucleon.core.config

import org.nucleon.api.config.ConfigService
import org.spongepowered.configurate.CommentedConfigurationNode
import org.spongepowered.configurate.ConfigurationNode
import org.spongepowered.configurate.ConfigurationOptions
import org.spongepowered.configurate.yaml.NodeStyle
import org.spongepowered.configurate.yaml.YamlConfigurationLoader
import java.nio.file.Files
import java.nio.file.Path

/**
 * Реализация [ConfigService] на Configurate + YAML.
 *
 * Каждый файл читается/пишется своим `YamlConfigurationLoader` с общим набором
 * сериализаторов [NucleonSerializers], блочным стилем и отступом 2. После записи
 * комментарии дописывает [YamlCommentWriter] (сам Configurate 4.2.0 их не пишет).
 */
internal class ConfigServiceImpl : ConfigService {

    override fun <T : Any> load(path: Path, type: Class<T>, default: T): T {
        val loader = loaderFor(path)
        val root = loader.load()

        // Файла нет (или он пуст) — пишем дефолты со всеми комментариями.
        if (root.empty()) {
            root.set(type, default)
            saveWithComments(loader, path, root)
            return default
        }

        // Файл есть — читаем поверх дефолтов. Перезаписываем файл ТОЛЬКО если в коде
        // появились новые поля (которых нет в файле). Иначе не трогаем — сохраняем
        // ручные комментарии и форматирование администратора.
        val loaded = root.get(type) ?: default
        if (hasMissingKeys(actual = root, expected = defaultNodeFor(type, default))) {
            root.set(type, loaded)
            saveWithComments(loader, path, root)
        }
        return loaded
    }

    /** Узел с полными дефолтами типа — эталон набора ключей. */
    private fun <T : Any> defaultNodeFor(type: Class<T>, default: T): ConfigurationNode {
        val node = CommentedConfigurationNode.root(
            ConfigurationOptions.defaults().serializers(NucleonSerializers.collection),
        )
        node.set(type, default)
        return node
    }

    /** Есть ли в [expected] ключ (на любой глубине), отсутствующий в [actual]. */
    private fun hasMissingKeys(actual: ConfigurationNode, expected: ConfigurationNode): Boolean {
        if (!expected.isMap) return false
        for ((key, expectedChild) in expected.childrenMap()) {
            val actualChild = actual.node(key)
            if (actualChild.virtual()) return true
            if (hasMissingKeys(actualChild, expectedChild)) return true
        }
        return false
    }

    override fun save(path: Path, config: Any) {
        val loader = loaderFor(path)
        val root = loader.load()
        root.set(config)
        saveWithComments(loader, path, root)
    }

    /** Сохраняет узел и дописывает YAML-комментарии из дерева. */
    private fun saveWithComments(loader: YamlConfigurationLoader, path: Path, root: CommentedConfigurationNode) {
        loader.save(root)
        YamlCommentWriter.inject(path, root)
    }

    /** Создаёт загрузчик под конкретный файл (и его родительские папки). */
    private fun loaderFor(path: Path): YamlConfigurationLoader {
        path.parent?.let { Files.createDirectories(it) }
        return YamlConfigurationLoader.builder()
            .path(path)
            .nodeStyle(NodeStyle.BLOCK)
            .indent(2)
            .defaultOptions { options -> options.serializers(NucleonSerializers.collection) }
            .build()
    }
}
