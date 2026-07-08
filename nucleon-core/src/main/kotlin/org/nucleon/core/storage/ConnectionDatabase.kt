package org.nucleon.core.storage

import org.nucleon.api.storage.Database
import org.nucleon.api.storage.Row
import java.sql.Connection

/**
 * [Database] поверх **одного** соединения — используется внутри
 * [HikariDatabase.transaction]. Соединением (commit/rollback/close) владеет
 * транзакция, поэтому [close] здесь ничего не делает, а вложенный [transaction]
 * просто продолжает текущую.
 */
internal class ConnectionDatabase(private val connection: Connection) : Database {

    override suspend fun update(sql: String, vararg params: Any?): Int =
        JdbcExecutor.update(connection, sql, params)

    override suspend fun <T> query(sql: String, vararg params: Any?, mapper: (Row) -> T): List<T> =
        JdbcExecutor.query(connection, sql, params, mapper)

    override suspend fun <T> queryFirst(sql: String, vararg params: Any?, mapper: (Row) -> T): T? =
        JdbcExecutor.queryFirst(connection, sql, params, mapper)

    override suspend fun execute(sql: String) = JdbcExecutor.execute(connection, sql)

    override suspend fun <T> transaction(block: suspend (Database) -> T): T = block(this)

    override fun close() = Unit
}
