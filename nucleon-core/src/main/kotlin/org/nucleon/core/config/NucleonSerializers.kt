package org.nucleon.core.config

import org.nucleon.api.util.SimpleLocation
import org.nucleon.core.config.serializer.SimpleLocationSerializer
import org.spongepowered.configurate.kotlin.dataClassFieldDiscoverer
import org.spongepowered.configurate.kotlin.extensions.addProcessor
import org.spongepowered.configurate.kotlin.kotlinCommentsProcessor
import org.spongepowered.configurate.objectmapping.ObjectMapper
import org.spongepowered.configurate.objectmapping.meta.Comment
import org.spongepowered.configurate.serialize.TypeSerializerCollection

/**
 * Единый набор `TypeSerializer`-ов Nucleon (аналог старого `LuminosSerializerConfig`).
 *
 * Строится поверх стандартных сериализаторов Configurate и добавляет:
 * - объектный маппер, понимающий Kotlin `data class` и аннотацию `@Comment`;
 * - сериализаторы сложных типов Nucleon (пока [SimpleLocation]; `ItemStack`,
 *   `PotionEffect`, `ItemConfig`, `MenuConfig` добавятся со своими модулями).
 *
 * Коллекция ленивая и общая — собирается один раз.
 */
internal object NucleonSerializers {

    /**
     * Объектный маппер, понимающий Kotlin `data class` (через
     * [dataClassFieldDiscoverer]) и переносящий `@Comment` с Kotlin-полей
     * в YAML (через [kotlinCommentsProcessor] — стандартный `objectMapperFactory()`
     * его не подключает, поэтому собираем фабрику вручную).
     */
    private val kotlinObjectMapper: ObjectMapper.Factory =
        ObjectMapper.factoryBuilder()
            .addDiscoverer(dataClassFieldDiscoverer())
            .addProcessor(Comment::class, kotlinCommentsProcessor())
            .build()

    /** Общая коллекция сериализаторов (built-in Configurate + типы Nucleon). */
    val collection: TypeSerializerCollection by lazy {
        TypeSerializerCollection.defaults()
            .childBuilder()
            .registerAnnotatedObjects(kotlinObjectMapper)
            .register(SimpleLocation::class.java, SimpleLocationSerializer)
            .build()
    }
}
