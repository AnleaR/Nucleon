package org.nucleon.core.storage

import org.nucleon.api.storage.Row
import java.sql.ResultSet
import java.util.UUID

/**
 * [Row] поверх JDBC [ResultSet]. Один экземпляр переиспользуется по мере
 * продвижения курсора внутри одного запроса — наружу сам ResultSet не отдаётся.
 */
internal class ResultSetRow(private val resultSet: ResultSet) : Row {

    override fun string(column: String): String? = resultSet.getString(column)

    override fun int(column: String): Int = resultSet.getInt(column)

    override fun long(column: String): Long = resultSet.getLong(column)

    override fun double(column: String): Double = resultSet.getDouble(column)

    override fun boolean(column: String): Boolean = resultSet.getBoolean(column)

    override fun uuid(column: String): UUID? = resultSet.getString(column)?.let(UUID::fromString)

    override fun bytes(column: String): ByteArray? = resultSet.getBytes(column)

    override fun isNull(column: String): Boolean {
        resultSet.getObject(column)
        return resultSet.wasNull()
    }
}
