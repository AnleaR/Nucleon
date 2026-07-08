package org.nucleon.api.storage

/**
 * Паттерн «репозиторий»: типизированный доступ к сущностям [T] по ключу [ID].
 *
 * Nucleon даёт контракт; конкретную реализацию плагин пишет поверх [Database]
 * (обычно один репозиторий на таблицу). Все операции — `suspend`.
 *
 * ```kotlin
 * class ClanRepository(private val db: Database) : Repository<Clan, UUID> {
 *     override suspend fun findById(id: UUID): Clan? =
 *         db.queryFirst("SELECT * FROM clans WHERE id = ?", id) { it.toClan() }
 *     // ...
 * }
 * ```
 */
interface Repository<T, ID> {

    /** Находит сущность по идентификатору или `null`. */
    suspend fun findById(id: ID): T?

    /** Возвращает все сущности. */
    suspend fun findAll(): List<T>

    /** Сохраняет (вставляет или обновляет) сущность. */
    suspend fun save(entity: T)

    /** Удаляет сущность по идентификатору. */
    suspend fun deleteById(id: ID)

    /** Проверяет наличие сущности по идентификатору. */
    suspend fun existsById(id: ID): Boolean
}
