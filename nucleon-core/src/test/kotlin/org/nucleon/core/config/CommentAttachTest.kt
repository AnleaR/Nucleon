package org.nucleon.core.config

import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Assertions.assertEquals
import org.spongepowered.configurate.CommentedConfigurationNode

/** Проверяет, что @Comment долетает до узла в памяти (даже если писатель его не выводит). */
class CommentAttachTest {

    @Test
    fun `@Comment оседает на узле после маппинга`() {
        val node = CommentedConfigurationNode.root(
            org.spongepowered.configurate.ConfigurationOptions.defaults()
                .serializers(NucleonSerializers.collection),
        )
        node.set(SampleConfig::class.java, SampleConfig())

        val hostComment = node.node("host").comment()
        println("comment on host = '$hostComment'")
        assertEquals("Хост базы данных", hostComment)
    }
}
