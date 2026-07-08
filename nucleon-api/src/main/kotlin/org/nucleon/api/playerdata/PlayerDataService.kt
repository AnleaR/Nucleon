package org.nucleon.api.playerdata

import org.bukkit.entity.Player

/**
 * Глобальное хранилище данных игроков, управляемое Nucleon.
 *
 * Данные грузятся из БД Nucleon при входе игрока и сохраняются при выходе;
 * [get] отдаёт закэшированный контейнер. Фича включается в конфиге Nucleon
 * (там же креды БД) — если выключена, сервис не регистрируется.
 */
interface PlayerDataService {

    /**
     * Контейнер данных игрока (из кэша; при входе он уже загружен).
     * Если игрок ещё не загружен, вернётся пустой контейнер.
     */
    fun get(player: Player): DataContainer

    /** Принудительно сохранить данные игрока в БД. */
    suspend fun save(player: Player)
}
