package org.nucleon.api.playerdata

import java.util.concurrent.ConcurrentHashMap

/**
 * Одна запись в [DataContainer]: значение + как оно истекает.
 *
 * Внутреннее представление [Expiry] уже «разложенное» для хранения (без
 * длительностей): `expiresAt` = абсолютный момент истечения в миллисекундах
 * эпохи (или `null`), `untilWipe` = жить до вайпа. Именно это и кладётся в JSON.
 *
 * @property value строковое значение
 * @property expiresAt момент истечения (epoch millis) или `null`, если не по времени
 * @property untilWipe `true` — запись снимается при вайпе, по времени не истекает
 */
data class DataValue(
    val value: String,
    val expiresAt: Long? = null,
    val untilWipe: Boolean = false,
) {
    /** Истекла ли запись к моменту [now] (epoch millis). */
    fun isExpired(now: Long): Boolean = expiresAt != null && now >= expiresAt

    companion object {
        /** Строит [DataValue] из [Expiry], фиксируя срок относительно [now]. */
        fun of(value: String, expiry: Expiry, now: Long): DataValue = when (expiry) {
            is Expiry.Never -> DataValue(value)
            is Expiry.UntilWipe -> DataValue(value, untilWipe = true)
            is Expiry.After -> DataValue(value, expiresAt = now + expiry.duration.inWholeMilliseconds)
        }
    }
}

/**
 * Типизированные кастомные данные игрока с TTL. Значения — строки (сложные
 * типы сериализует сам плагин), срок задаётся через [Expiry].
 *
 * Хранится нормальным JSON (см. кодек в ядре) — без старого костыля с
 * `Map.toString()` и ручным парсингом по `,`/`=`.
 *
 * ```kotlin
 * data.set("subscription", "premium", Expiry.After(30.days))
 * val color: String? = data.get("chat.color")
 * ```
 *
 * Истёкшие по времени записи вычищаются лениво при обращении.
 */
class DataContainer internal constructor(
    private val entries: MutableMap<String, DataValue>,
    private val now: () -> Long,
) {
    /**
     * Пустой контейнер (время — системные часы).
     *
     * Хранилище — `ConcurrentHashMap`: `set`/`get` вызываются с игрового потока,
     * а `snapshot()`/`purgeExpired()` — с IO-корутины при сохранении, поэтому
     * доступ обязан быть потокобезопасным.
     */
    constructor(now: () -> Long = System::currentTimeMillis) : this(ConcurrentHashMap(), now)

    /** Значение по ключу или `null`, если его нет либо оно истекло. */
    fun get(key: String): String? {
        val entry = entries[key] ?: return null
        if (entry.isExpired(now())) {
            entries.remove(key)
            return null
        }
        return entry.value
    }

    /** Записывает [value] под [key] со сроком [expiry] (по умолчанию — вечно). */
    fun set(key: String, value: String, expiry: Expiry = Expiry.Never) {
        entries[key] = DataValue.of(value, expiry, now())
    }

    /** Есть ли живое (не истёкшее) значение по ключу. */
    fun has(key: String): Boolean = get(key) != null

    /** Удаляет ключ. */
    fun remove(key: String) {
        entries.remove(key)
    }

    /** Снимает все записи «до вайпа» (вызывается при вайпе сервера). */
    fun clearUntilWipe() {
        entries.entries.removeIf { it.value.untilWipe }
    }

    /** Живые ключи (истёкшие предварительно вычищаются). */
    fun keys(): Set<String> {
        purgeExpired()
        return entries.keys.toSet()
    }

    /** Пуст ли контейнер (после вычистки истёкших). */
    fun isEmpty(): Boolean {
        purgeExpired()
        return entries.isEmpty()
    }

    /** Снимок живых записей для сериализации. */
    fun snapshot(): Map<String, DataValue> {
        purgeExpired()
        return entries.toMap()
    }

    private fun purgeExpired() {
        val moment = now()
        entries.entries.removeIf { it.value.isExpired(moment) }
    }

    companion object {
        /** Восстанавливает контейнер из снимка (при загрузке из JSON). */
        fun fromSnapshot(
            snapshot: Map<String, DataValue>,
            now: () -> Long = System::currentTimeMillis,
        ): DataContainer = DataContainer(ConcurrentHashMap(snapshot), now)
    }
}
