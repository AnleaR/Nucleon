package org.nucleon.core.config.serializer

import org.nucleon.api.util.SimpleLocation
import org.spongepowered.configurate.ConfigurationNode
import org.spongepowered.configurate.serialize.SerializationException
import org.spongepowered.configurate.serialize.TypeSerializer
import java.lang.reflect.Type

/**
 * Configurate-сериализатор для [SimpleLocation]: раскладывает локацию на
 * читаемые поля `world/x/y/z/yaw/pitch` в YAML и собирает обратно.
 *
 * `object` без состояния — регистрируется один раз в [org.nucleon.core.config.NucleonSerializers].
 */
internal object SimpleLocationSerializer : TypeSerializer<SimpleLocation> {

    /** Читает [SimpleLocation] из узла конфига. */
    override fun deserialize(type: Type, node: ConfigurationNode): SimpleLocation {
        val world = node.node("world").string
            ?: throw SerializationException(node, type, "У локации отсутствует поле 'world'")
        return SimpleLocation(
            world = world,
            x = node.node("x").double,
            y = node.node("y").double,
            z = node.node("z").double,
            yaw = node.node("yaw").float,
            pitch = node.node("pitch").float,
        )
    }

    /** Записывает [SimpleLocation] в узел конфига. */
    override fun serialize(type: Type, obj: SimpleLocation?, node: ConfigurationNode) {
        if (obj == null) {
            node.raw(null)
            return
        }
        node.node("world").set(obj.world)
        node.node("x").set(obj.x)
        node.node("y").set(obj.y)
        node.node("z").set(obj.z)
        node.node("yaw").set(obj.yaw)
        node.node("pitch").set(obj.pitch)
    }
}
