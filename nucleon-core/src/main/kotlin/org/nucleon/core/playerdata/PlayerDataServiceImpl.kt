package org.nucleon.core.playerdata

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import net.kyori.adventure.text.Component
import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.Listener
import org.bukkit.event.player.AsyncPlayerPreLoginEvent
import org.bukkit.event.player.PlayerQuitEvent
import org.bukkit.plugin.Plugin
import org.nucleon.api.playerdata.DataContainer
import org.nucleon.api.playerdata.PlayerDataService
import org.nucleon.api.storage.Database
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlin.time.Duration.Companion.minutes

/**
 * Глобальное хранилище данных игроков в БД Nucleon.
 *
 * Защита от потери данных:
 * - если загрузка на входе упала — вход **запрещается** (данные не затираются пустотой);
 * - сохраняются только **успешно загруженные** игроки ([loaded]);
 * - доступ к каждому игроку сериализуется per-UUID [Mutex] (гонка quit→rejoin);
 * - периодическое **автосохранение** (крэш сервера не теряет сессию);
 * - ошибки сохранения логируются, кэш не чистится «вслепую».
 */
internal class PlayerDataServiceImpl(
    private val plugin: Plugin,
    private val database: Database,
) : PlayerDataService, Listener {

    private val cache = ConcurrentHashMap<UUID, DataContainer>()
    private val loaded: MutableSet<UUID> = ConcurrentHashMap.newKeySet()
    private val locks = ConcurrentHashMap<UUID, Mutex>()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val logger = plugin.logger

    /** Создаёт таблицу, подписывается на события и запускает автосохранение. */
    fun start() {
        runBlocking {
            database.execute(
                "CREATE TABLE IF NOT EXISTS player_data (" +
                    "uuid VARCHAR(36) PRIMARY KEY, data TEXT NOT NULL DEFAULT '{}')",
            )
        }
        plugin.server.pluginManager.registerEvents(this, plugin)
        scope.launch {
            while (isActive) {
                delay(AUTOSAVE_INTERVAL)
                saveAllLoaded()
            }
        }
    }

    override fun get(player: Player): DataContainer = cache.getOrPut(player.uniqueId) { DataContainer() }

    override suspend fun save(player: Player) = withLock(player.uniqueId) { saveByUuid(player.uniqueId) }

    /** Грузим данные заранее, в асинхронном потоке логина. */
    @EventHandler
    fun onPreLogin(event: AsyncPlayerPreLoginEvent) {
        val uuid = event.uniqueId
        try {
            val container = runBlocking { withLock(uuid) { load(uuid) } }
            cache[uuid] = container
            loaded += uuid
        } catch (error: Exception) {
            // Не помечаем loaded → onQuit не перезапишет БД пустотой. Вход запрещаем,
            // чтобы игрок не играл без данных и не затёр их.
            logger.severe("Не удалось загрузить данные $uuid: ${error.message}")
            event.disallow(
                AsyncPlayerPreLoginEvent.Result.KICK_OTHER,
                Component.text("Не удалось загрузить ваши данные. Зайдите чуть позже."),
            )
        }
    }

    /** Сохраняем и выгружаем из кэша при выходе. */
    @EventHandler
    fun onQuit(event: PlayerQuitEvent) {
        val uuid = event.player.uniqueId
        scope.launch {
            try {
                withLock(uuid) { saveByUuid(uuid) }
            } catch (error: Exception) {
                logger.severe("Ошибка сохранения данных $uuid: ${error.message}")
            } finally {
                cache.remove(uuid)
                loaded.remove(uuid)
                locks.remove(uuid)
            }
        }
    }

    private suspend fun load(uuid: UUID): DataContainer {
        val json = database.queryFirst("SELECT data FROM player_data WHERE uuid = ?", uuid.toString()) {
            it.string("data")
        }
        return PlayerDataCodec.fromJson(json ?: "")
    }

    private suspend fun saveByUuid(uuid: UUID) {
        // Никогда не сохраняем незагруженное — иначе затрём реальные данные пустотой.
        if (uuid !in loaded) return
        val container = cache[uuid] ?: return
        val json = PlayerDataCodec.toJson(container)
        database.update(
            "INSERT INTO player_data (uuid, data) VALUES (?, ?) " +
                "ON CONFLICT (uuid) DO UPDATE SET data = ?",
            uuid.toString(), json, json,
        )
    }

    private suspend fun saveAllLoaded() {
        for (uuid in loaded.toList()) {
            try {
                withLock(uuid) { saveByUuid(uuid) }
            } catch (error: Exception) {
                logger.severe("Автосохранение $uuid не удалось: ${error.message}")
            }
        }
    }

    private suspend fun <T> withLock(uuid: UUID, block: suspend () -> T): T =
        locks.getOrPut(uuid) { Mutex() }.withLock { block() }

    /** Синхронно сохраняет всех и останавливает корутины (при выключении). */
    fun shutdown() {
        runBlocking { saveAllLoaded() }
        scope.cancel()
    }

    private companion object {
        val AUTOSAVE_INTERVAL = 5.minutes
    }
}
