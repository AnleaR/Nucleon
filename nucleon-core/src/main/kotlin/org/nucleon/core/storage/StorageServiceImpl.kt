package org.nucleon.core.storage

import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource
import org.nucleon.api.storage.Database
import org.nucleon.api.storage.DatabaseCredentials
import org.nucleon.api.storage.StorageService

/**
 * Реализация [StorageService]: строит пул HikariCP под PostgreSQL.
 *
 * URL/драйвер — единственное место с Postgres-спецификой; сама [Database]
 * от СУБД не зависит, так что другие драйверы добавятся здесь же позже.
 */
internal class StorageServiceImpl : StorageService {

    override fun connect(credentials: DatabaseCredentials): Database {
        val config = HikariConfig().apply {
            jdbcUrl = "jdbc:postgresql://${credentials.host}:${credentials.port}/${credentials.database}"
            username = credentials.user
            password = credentials.password
            maximumPoolSize = credentials.maxPoolSize
            driverClassName = "org.postgresql.Driver"
            poolName = "nucleon-${credentials.database}"
        }
        return HikariDatabase(HikariDataSource(config))
    }
}
