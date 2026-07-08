package org.nucleon.core.storage

import org.nucleon.api.storage.Row
import java.sql.Connection
import java.sql.PreparedStatement

/**
 * Блокирующие JDBC-операции над **конкретным** соединением. Общая логика для
 * пула ([HikariDatabase]) и транзакций ([ConnectionDatabase]); всегда параметрная.
 */
internal object JdbcExecutor {

    fun update(connection: Connection, sql: String, params: Array<out Any?>): Int =
        connection.prepareStatement(sql).use { statement ->
            bind(statement, params)
            statement.executeUpdate()
        }

    fun <T> query(connection: Connection, sql: String, params: Array<out Any?>, mapper: (Row) -> T): List<T> =
        connection.prepareStatement(sql).use { statement ->
            bind(statement, params)
            statement.executeQuery().use { resultSet ->
                val row = ResultSetRow(resultSet)
                val result = ArrayList<T>()
                while (resultSet.next()) {
                    result += mapper(row)
                }
                result
            }
        }

    fun <T> queryFirst(connection: Connection, sql: String, params: Array<out Any?>, mapper: (Row) -> T): T? =
        connection.prepareStatement(sql).use { statement ->
            bind(statement, params)
            statement.executeQuery().use { resultSet ->
                if (resultSet.next()) mapper(ResultSetRow(resultSet)) else null
            }
        }

    fun execute(connection: Connection, sql: String) {
        connection.createStatement().use { it.execute(sql) }
    }

    /** Биндит параметры в `?`-плейсхолдеры по порядку (1-based). */
    private fun bind(statement: PreparedStatement, params: Array<out Any?>) {
        params.forEachIndexed { index, value -> statement.setObject(index + 1, value) }
    }
}
