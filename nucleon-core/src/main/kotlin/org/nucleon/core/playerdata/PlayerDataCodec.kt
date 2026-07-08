package org.nucleon.core.playerdata

import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import org.nucleon.api.playerdata.DataContainer
import org.nucleon.api.playerdata.DataValue

/**
 * Сериализация [DataContainer] ↔ JSON через Gson (предоставляется сервером).
 *
 * Заменяет старый костыль `Map.toString()` + ручной парсинг: значения с любыми
 * символами (`,`, `=`, кавычки) сохраняются корректно.
 */
internal object PlayerDataCodec {

    private val gson = Gson()
    private val mapType = object : TypeToken<Map<String, DataValue>>() {}.type

    /** Контейнер → JSON (истёкшие записи в снимок не попадают). */
    fun toJson(container: DataContainer): String = gson.toJson(container.snapshot())

    /** JSON → контейнер (пустой/битый вход даёт пустой контейнер). */
    fun fromJson(json: String): DataContainer {
        if (json.isBlank()) return DataContainer()
        val snapshot: Map<String, DataValue> = gson.fromJson(json, mapType) ?: return DataContainer()
        return DataContainer.fromSnapshot(snapshot)
    }
}
