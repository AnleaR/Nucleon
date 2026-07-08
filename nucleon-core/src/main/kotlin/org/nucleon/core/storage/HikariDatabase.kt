package org.nucleon.core.storage

import com.zaxxer.hikari.HikariDataSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.nucleon.api.storage.Database
import org.nucleon.api.storage.Row

/**
 * Реализация [Database] на HikariCP.
 *
 * Каждый запрос берёт соединение из пула и выполняется на [Dispatchers.IO]
 * (блокирующий JDBC не задевает игровой поток). Транзакция удерживает одно
 * соединение на всё время [transaction].
 */
internal class HikariDatabase(private val dataSource: HikariDataSource) : Database {

    override suspend fun update(sql: String, vararg params: Any?): Int = withContext(Dispatchers.IO) {
        dataSource.connection.use { JdbcExecutor.update(it, sql, params) }
    }

    override suspend fun <T> query(sql: String, vararg params: Any?, mapper: (Row) -> T): List<T> =
        withContext(Dispatchers.IO) {
            dataSource.connection.use { JdbcExecutor.query(it, sql, params, mapper) }
        }

    override suspend fun <T> queryFirst(sql: String, vararg params: Any?, mapper: (Row) -> T): T? =
        withContext(Dispatchers.IO) {
            dataSource.connection.use { JdbcExecutor.queryFirst(it, sql, params, mapper) }
        }

    override suspend fun execute(sql: String) {
        withContext(Dispatchers.IO) {
            dataSource.connection.use { JdbcExecutor.execute(it, sql) }
        }
    }

    override suspend fun <T> transaction(block: suspend (Database) -> T): T = withContext(Dispatchers.IO) {
        dataSource.connection.use { connection ->
            val previousAutoCommit = connection.autoCommit
            connection.autoCommit = false
            try {
                val result = block(ConnectionDatabase(connection))
                connection.commit()
                result
            } catch (error: Throwable) {
                runCatching { connection.rollback() }
                throw error
            } finally {
                runCatching { connection.autoCommit = previousAutoCommit }
            }
        }
    }

    override fun close() = dataSource.close()
}
