package org.nucleon.api.storage

import java.util.UUID

/**
 * Одна строка результата запроса — тонкая типизированная обёртка над JDBC
 * (сам `ResultSet` наружу не торчит). Колонки адресуются по имени.
 */
interface Row {

    /** Строка (или `null`, если в колонке NULL). */
    fun string(column: String): String?

    /** Целое (0, если NULL). */
    fun int(column: String): Int

    /** Длинное целое (0, если NULL). */
    fun long(column: String): Long

    /** Дробное (0.0, если NULL). */
    fun double(column: String): Double

    /** Логическое (false, если NULL). */
    fun boolean(column: String): Boolean

    /** UUID из строкового представления (или `null`). */
    fun uuid(column: String): UUID?

    /** Массив байт (или `null`). */
    fun bytes(column: String): ByteArray?

    /** `true`, если в колонке NULL. */
    fun isNull(column: String): Boolean
}

/**
 * Абстракция над базой данных: **только параметрные `suspend`-запросы**.
 *
 * Параметры всегда передаются отдельно и биндятся как `?` — никакой склейки
 * строк (это закрывает SQL-инъекции по построению, старый блоклист не нужен).
 * Запросы выполняются на IO-потоке, наружу — идиоматичные корутины.
 *
 * Абстракция не завязана на конкретную СУБД; первая реализация — PostgreSQL.
 *
 * ```kotlin
 * db.update("UPDATE clans SET balance = ? WHERE id = ?", clan.balance, clan.id)
 * val names = db.query("SELECT name FROM clans WHERE owner = ?", ownerId) { it.string("name") }
 * ```
 */
interface Database : AutoCloseable {

    /**
     * Выполняет INSERT/UPDATE/DELETE и возвращает число затронутых строк.
     * @param params значения для `?`-плейсхолдеров по порядку
     */
    suspend fun update(sql: String, vararg params: Any?): Int

    /**
     * Выполняет SELECT и отображает каждую строку через [mapper].
     * @param params значения для `?`-плейсхолдеров по порядку
     */
    suspend fun <T> query(sql: String, vararg params: Any?, mapper: (Row) -> T): List<T>

    /** Как [query], но возвращает первую строку или `null`. */
    suspend fun <T> queryFirst(sql: String, vararg params: Any?, mapper: (Row) -> T): T?

    /** Выполняет DDL/произвольный statement без параметров (напр. CREATE TABLE). */
    suspend fun execute(sql: String)

    /**
     * Выполняет [block] в транзакции на одном соединении: при успехе —
     * commit, при любом исключении — rollback (исключение пробрасывается).
     * Переданная в [block] [Database] работает поверх того же соединения.
     *
     * ```kotlin
     * db.transaction { tx ->
     *     tx.update("UPDATE accounts SET balance = balance - ? WHERE id = ?", sum, from)
     *     tx.update("UPDATE accounts SET balance = balance + ? WHERE id = ?", sum, to)
     * }
     * ```
     */
    suspend fun <T> transaction(block: suspend (Database) -> T): T

    /**
     * Применяет миграции схемы. Каждая — пара `версия to SQL`; применяются по
     * порядку только те, чья версия выше текущей (хранится в таблице
     * `nucleon_schema_version`). Каждая миграция идёт в отдельной транзакции.
     *
     * ```kotlin
     * db.migrate(
     *     1 to "CREATE TABLE clans(id UUID PRIMARY KEY, name TEXT)",
     *     2 to "ALTER TABLE clans ADD COLUMN balance BIGINT DEFAULT 0",
     * )
     * ```
     */
    suspend fun migrate(vararg migrations: Pair<Int, String>) {
        execute("CREATE TABLE IF NOT EXISTS nucleon_schema_version (version INT NOT NULL)")
        val current = queryFirst("SELECT version FROM nucleon_schema_version") { it.int("version") }
            ?: 0.also { update("INSERT INTO nucleon_schema_version (version) VALUES (0)") }

        for ((version, sql) in migrations.filter { it.first > current }.sortedBy { it.first }) {
            transaction { tx ->
                tx.execute(sql)
                tx.update("UPDATE nucleon_schema_version SET version = ?", version)
            }
        }
    }

    /** Закрывает пул соединений. */
    override fun close()
}
