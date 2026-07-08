package org.nucleon.core.config

import org.spongepowered.configurate.CommentedConfigurationNode
import java.nio.file.Files
import java.nio.file.Path

/**
 * Дописывает YAML-комментарии, которые Configurate 4.2.0 не выводит сам.
 *
 * Комментарии `@Comment` корректно оседают на узлах в памяти — отсюда мы
 * собираем карту `путь ключей → комментарий` и вставляем `#`-строки в уже
 * записанный файл, ориентируясь по отступам (блочный YAML, отступ 2).
 *
 * Ограничение: комментарии поддержаны на ключах карт (поля `@ConfigSerializable`
 * data-классов); внутри элементов списков — нет.
 */
internal object YamlCommentWriter {

    private val keyPattern = Regex("^(\\s*)([A-Za-z0-9_-]+):")

    /** Вставляет комментарии из дерева [root] в YAML-файл [path]. */
    fun inject(path: Path, root: CommentedConfigurationNode) {
        val comments = HashMap<List<String>, String>()
        collect(root, emptyList(), comments)
        if (comments.isEmpty()) return

        val output = ArrayList<String>()
        val pathStack = ArrayList<String>()
        for (line in Files.readAllLines(path)) {
            val match = keyPattern.find(line)
            if (match != null) {
                val indent = match.groupValues[1]
                val depth = indent.length / 2
                while (pathStack.size > depth) pathStack.removeAt(pathStack.size - 1)
                pathStack.add(match.groupValues[2])

                comments[pathStack.toList()]?.let { comment ->
                    for (commentLine in comment.split("\n")) {
                        output.add("$indent# ${commentLine.trimEnd()}")
                    }
                }
            }
            output.add(line)
        }
        Files.write(path, output)
    }

    private fun collect(
        node: CommentedConfigurationNode,
        path: List<String>,
        out: MutableMap<List<String>, String>,
    ) {
        if (path.isNotEmpty()) node.comment()?.let { out[path] = it }
        if (node.isMap) {
            for ((key, child) in node.childrenMap()) {
                collect(child as CommentedConfigurationNode, path + key.toString(), out)
            }
        }
    }
}
