package org.nucleon.core.storage

import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.util.UUID

/** Тестирует параметрные suspend-запросы и маппинг строк на H2 in-memory. */
class HikariDatabaseTest {

    /** Свежая изолированная H2-база на каждый тест. */
    private fun database(): HikariDatabase {
        val config = HikariConfig().apply {
            jdbcUrl = "jdbc:h2:mem:test_${UUID.randomUUID()};DB_CLOSE_DELAY=-1"
            driverClassName = "org.h2.Driver"
        }
        return HikariDatabase(HikariDataSource(config))
    }

    @Test
    fun `параметрные запросы и маппинг строк`() = runBlocking {
        val db = database()
        db.execute("CREATE TABLE users(id INT PRIMARY KEY, name VARCHAR(50), coins BIGINT)")

        assertEquals(1, db.update("INSERT INTO users(id, name, coins) VALUES(?, ?, ?)", 1, "AnleaR", 100L))
        db.update("INSERT INTO users(id, name, coins) VALUES(?, ?, ?)", 2, "Bob", 50L)

        val names = db.query("SELECT name FROM users ORDER BY id") { it.string("name") }
        assertEquals(listOf("AnleaR", "Bob"), names)

        val bob = db.queryFirst("SELECT * FROM users WHERE id = ?", 2) { it.string("name") to it.long("coins") }
        assertEquals("Bob" to 50L, bob)

        assertEquals(null, db.queryFirst("SELECT * FROM users WHERE id = ?", 999) { it.string("name") })
        db.close()
    }

    @Test
    fun `транзакция коммитит при успехе и откатывает при ошибке`() = runBlocking {
        val db = database()
        db.execute("CREATE TABLE acc(id INT PRIMARY KEY, balance INT)")
        db.update("INSERT INTO acc(id, balance) VALUES(1, 100)")
        db.update("INSERT INTO acc(id, balance) VALUES(2, 0)")

        // Успешный перевод — коммит.
        db.transaction { tx ->
            tx.update("UPDATE acc SET balance = balance - ? WHERE id = ?", 40, 1)
            tx.update("UPDATE acc SET balance = balance + ? WHERE id = ?", 40, 2)
        }
        assertEquals(60L to 40L, balances(db))

        // Ошибка в середине — откат (балансы не меняются).
        runCatching {
            db.transaction { tx ->
                tx.update("UPDATE acc SET balance = balance - ? WHERE id = ?", 30, 1)
                error("сбой перевода")
            }
        }
        assertEquals(60L to 40L, balances(db), "после отката балансы прежние")
        db.close()
    }

    private suspend fun balances(db: HikariDatabase): Pair<Long, Long> {
        val a = db.queryFirst("SELECT balance FROM acc WHERE id = 1") { it.long("balance") }!!
        val b = db.queryFirst("SELECT balance FROM acc WHERE id = 2") { it.long("balance") }!!
        return a to b
    }

    @Test
    fun `миграции применяются по порядку и только новые`() = runBlocking {
        val db = database()
        db.migrate(
            1 to "CREATE TABLE t(id INT PRIMARY KEY)",
            2 to "ALTER TABLE t ADD COLUMN name VARCHAR(50)",
        )
        // Повторный вызов с теми же версиями — no-op (уже на версии 2).
        db.migrate(1 to "DROP TABLE t", 2 to "DROP TABLE t")

        db.update("INSERT INTO t(id, name) VALUES(?, ?)", 1, "ok")
        assertEquals(2, db.queryFirst("SELECT version FROM nucleon_schema_version") { it.int("version") })
        assertEquals("ok", db.queryFirst("SELECT name FROM t WHERE id = 1") { it.string("name") })
        db.close()
    }

    @Test
    fun `параметр защищает от SQL-инъекции`() = runBlocking {
        val db = database()
        db.execute("CREATE TABLE t(name VARCHAR(100))")

        // Классическая инъекция как ЗНАЧЕНИЕ параметра — таблица должна уцелеть.
        val payload = "a'); DROP TABLE t;--"
        db.update("INSERT INTO t(name) VALUES(?)", payload)

        val stored = db.queryFirst("SELECT name FROM t") { it.string("name") }
        assertEquals(payload, stored, "значение сохранено буквально, инъекция не выполнилась")
        db.close()
    }
}
