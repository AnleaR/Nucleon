package org.nucleon.api.util

import org.bukkit.Bukkit
import org.bukkit.Location
import org.bukkit.World

/**
 * Bukkit-независимая, **неизменяемая** позиция в мире — удобна для хранения
 * в конфигах/БД (world по имени, а не по ссылке на объект [World]).
 *
 * В отличие от старого `SimpleLocation` (мутабельный, с сеттерами) это
 * `data class`: потокобезопасен, даёт `equals`/`hashCode`/`copy` бесплатно.
 * Меняем поле через [copy]: `loc.copy(y = loc.y + 1)`.
 *
 * `yaw`/`pitch` по умолчанию нулевые — их можно не указывать.
 */
data class SimpleLocation(
    val world: String,
    val x: Double,
    val y: Double,
    val z: Double,
    val yaw: Float = 0f,
    val pitch: Float = 0f,
) {
    /** Координата блока по X (floor, как у Bukkit). */
    val blockX: Int get() = kotlin.math.floor(x).toInt()

    /** Координата блока по Y (floor, как у Bukkit). */
    val blockY: Int get() = kotlin.math.floor(y).toInt()

    /** Координата блока по Z (floor, как у Bukkit). */
    val blockZ: Int get() = kotlin.math.floor(z).toInt()

    /** Загруженный мир по имени, либо `null`, если мир сейчас не загружен. */
    fun world(): World? = Bukkit.getWorld(world)

    /**
     * Bukkit-[Location]. Бросает [IllegalStateException], если мир не загружен —
     * это честная ошибка вместо тихого `Location` с `world = null`,
     * который потом падает где-то далеко NPE.
     */
    fun toLocation(): Location {
        val resolved = world()
            ?: error("Мир '$world' не загружен — не могу построить Location для $this")
        return Location(resolved, x, y, z, yaw, pitch)
    }

    /** Тот же [toLocation], но вернёт `null` вместо исключения при отсутствии мира. */
    fun toLocationOrNull(): Location? {
        val resolved = world() ?: return null
        return Location(resolved, x, y, z, yaw, pitch)
    }

    companion object {
        /** Снимок из Bukkit-[Location]. */
        fun from(location: Location): SimpleLocation {
            val worldName = location.world?.name
                ?: error("У Location нет мира — нечего сохранять в SimpleLocation")
            return SimpleLocation(
                world = worldName,
                x = location.x,
                y = location.y,
                z = location.z,
                yaw = location.yaw,
                pitch = location.pitch,
            )
        }
    }
}

/** Сахар: `location.toSimpleLocation()`. */
fun Location.toSimpleLocation(): SimpleLocation = SimpleLocation.from(this)
