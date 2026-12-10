package org.ensodai.avalonmediacard.database

import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource
import java.util.Properties
import kotlinx.coroutines.withContext
import org.ensodai.avalonmediacard.coroutines.ServerDispatchers
import org.flywaydb.core.Flyway
import org.jetbrains.exposed.v1.core.DatabaseConfig
import org.jetbrains.exposed.v1.core.Transaction
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.transactions.TransactionManager
import org.jetbrains.exposed.v1.jdbc.transactions.suspendTransaction
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.jetbrains.exposed.v1.migration.jdbc.MigrationUtils
import org.sqlite.SQLiteConfig


private const val DEFAULT_DB_URL = "jdbc:sqlite:avalon.db"
private const val DEFAULT_READ_POOL_SIZE = 10
private const val SQLITE_BUSY_TIMEOUT_MS = 30_000
private const val QUERY_TIMEOUT_SECONDS = 30
private const val SQLITE_INIT_SQL =
    "PRAGMA journal_mode=WAL; PRAGMA busy_timeout=30000; PRAGMA synchronous=NORMAL; PRAGMA foreign_keys=ON;"

object DatabaseFactory {
    private lateinit var writeDataSource: HikariDataSource
    private lateinit var readDataSource: HikariDataSource
    private var writeDb: Database? = null
    private var readDb: Database? = null

    var isSqlite: Boolean = true
        private set

    internal fun resolveWriteDatabase(): Database? {
        val current = TransactionManager.defaultDatabase
        return if (current != null && current === writeDb) writeDb else null
    }

    internal fun resolveReadDatabase(): Database? {
        val current = TransactionManager.defaultDatabase
        return if (current != null && current === writeDb) readDb else null
    }

    fun init() {
        if (::writeDataSource.isInitialized && !writeDataSource.isClosed) {
            return
        }

        val dbUrl = System.getenv("DB_URL") ?: DEFAULT_DB_URL
        isSqlite = dbUrl.startsWith("jdbc:sqlite:")
        val poolSize = System.getenv("DB_POOL_SIZE")?.toIntOrNull() ?: DEFAULT_READ_POOL_SIZE

        runFlywayMigrations(dbUrl = dbUrl, isSqlite = isSqlite)

        val dbConfig = DatabaseConfig {
            defaultQueryTimeout = QUERY_TIMEOUT_SECONDS
        }

        if (isSqlite) {
            writeDataSource = HikariDataSource(
                buildSqliteHikariConfig(
                    poolName = "avalon-sqlite-write",
                    dbUrl = dbUrl,
                    maxPoolSize = 1,
                    readOnly = false
                )
            )
            readDataSource = HikariDataSource(
                buildSqliteHikariConfig(
                    poolName = "avalon-sqlite-read",
                    dbUrl = dbUrl,
                    maxPoolSize = poolSize,
                    readOnly = true
                )
            )
            val reader = Database.connect(readDataSource, databaseConfig = dbConfig)
            val writer = Database.connect(writeDataSource, databaseConfig = dbConfig)
            readDb = reader
            writeDb = writer
        } else {
            writeDataSource = HikariDataSource(buildPostgresHikariConfig(dbUrl = dbUrl, maxPoolSize = poolSize))
            readDataSource = writeDataSource
            val pgDb = Database.connect(writeDataSource, databaseConfig = dbConfig)
            writeDb = pgDb
            readDb = pgDb
        }

        transaction(writeDb) {
            verifySchemaAlignment()
            setupTriggers()
        }
    }

    private fun runFlywayMigrations(dbUrl: String, isSqlite: Boolean) {
        val flywayConfig = if (isSqlite) {
            buildSqliteHikariConfig(
                poolName = "avalon-flyway",
                dbUrl = dbUrl,
                maxPoolSize = 1,
                readOnly = false
            )
        } else {
            buildPostgresHikariConfig(dbUrl = dbUrl, maxPoolSize = 1)
        }
        val flywayDataSource = HikariDataSource(flywayConfig)
        try {
            val flyway = Flyway.configure()
                .dataSource(flywayDataSource)
                .baselineOnMigrate(true)
                .baselineVersion("0")
                .load()
            flyway.repair()
            flyway.migrate()
        } finally {
            flywayDataSource.close()
        }
    }

    private fun buildSqliteHikariConfig(
        poolName: String,
        dbUrl: String,
        maxPoolSize: Int,
        readOnly: Boolean
    ): HikariConfig = HikariConfig().apply {
        this.poolName = poolName
        jdbcUrl = dbUrl
        driverClassName = "org.sqlite.JDBC"
        maximumPoolSize = maxPoolSize
        minimumIdle = 1
        isAutoCommit = true
        isReadOnly = readOnly
        connectionInitSql = SQLITE_INIT_SQL
        dataSourceProperties = createSqliteProperties(readOnly = readOnly)
        validate()
    }

    private fun buildPostgresHikariConfig(
        dbUrl: String,
        maxPoolSize: Int
    ): HikariConfig = HikariConfig().apply {
        poolName = "avalon-postgres"
        jdbcUrl = dbUrl
        driverClassName = "org.postgresql.Driver"
        username = System.getenv("DB_USER") ?: "postgres"
        password = System.getenv("DB_PASSWORD") ?: ""
        maximumPoolSize = maxPoolSize
        isAutoCommit = true
        validate()
    }

    private fun createSqliteProperties(readOnly: Boolean): Properties {
        val sqliteConfig = SQLiteConfig().apply {
            setJournalMode(SQLiteConfig.JournalMode.WAL)
            setSynchronous(SQLiteConfig.SynchronousMode.NORMAL)
            setBusyTimeout(SQLITE_BUSY_TIMEOUT_MS)
            enforceForeignKeys(true)
            setReadOnly(readOnly)
            if (!readOnly) {
                setTransactionMode(SQLiteConfig.TransactionMode.IMMEDIATE)
            }
        }
        return sqliteConfig.toProperties().apply {
            setProperty("mmap_size", "30000000000")
            setProperty("cache_size", "-10000")
        }
    }

    private fun verifySchemaAlignment() {
        val createStatements = MigrationUtils.statementsRequiredForDatabaseMigration(*AllDatabaseTables)
        val dropStatements = MigrationUtils.dropUnmappedColumnsStatements(*AllDatabaseTables)
        val criticalStatements = (createStatements + dropStatements)
            .filter { it.startsWith("CREATE ") || it.startsWith("ALTER ") }

        if (criticalStatements.isNotEmpty()) {
            val errorMsg =
                "Критическая ошибка старта: Схема БД (Flyway) не совпадает с кодом (Exposed Table)! " +
                    "Отсутствуют миграции для:\n" +
                    criticalStatements.joinToString("\n")
            System.err.println(errorMsg)
            throw IllegalStateException(errorMsg)
        }
    }

    private fun setupTriggers() {
        if (!isSqlite) return
        val existingTriggers = mutableSetOf<String>()
        TransactionManager.current().exec("SELECT name FROM sqlite_master WHERE type='trigger';") { rs ->
            while (rs.next()) {
                existingTriggers.add(rs.getString("name"))
            }
        }

        val tables = mutableListOf<String>()
        TransactionManager.current().exec(
            "SELECT name FROM sqlite_master WHERE type='table' AND name NOT LIKE 'sqlite_%' AND name NOT LIKE 'flyway_%';"
        ) { rs ->
            while (rs.next()) {
                tables.add(rs.getString("name"))
            }
        }

        for (table in tables) {
            val triggerName = "trg_update_${table}_updated_at"
            if (triggerName in existingTriggers) continue

            var hasUpdatedAt = false
            var pkColumn = "id"
            TransactionManager.current().exec("PRAGMA table_info($table);") { rs ->
                while (rs.next()) {
                    val columnName = rs.getString("name")
                    if (columnName == "updated_at") {
                        hasUpdatedAt = true
                    }
                    if (rs.getInt("pk") > 0) {
                        pkColumn = columnName
                    }
                }
            }

            if (hasUpdatedAt) {
                val triggerSql = """
                    CREATE TRIGGER IF NOT EXISTS $triggerName
                    AFTER UPDATE ON $table
                    FOR EACH ROW
                    WHEN (NEW.updated_at IS OLD.updated_at OR NEW.updated_at IS NULL)
                    BEGIN
                        UPDATE $table
                        SET updated_at = CURRENT_TIMESTAMP
                        WHERE $pkColumn = OLD.$pkColumn;
                    END;
                """.trimIndent()
                TransactionManager.current().exec(triggerSql) { }
            }
        }
    }

    fun close() {
        val hasSeparateReadPool =
            ::readDataSource.isInitialized && (!::writeDataSource.isInitialized || readDataSource !== writeDataSource)
        if (hasSeparateReadPool) {
            readDataSource.close()
        }
        if (::writeDataSource.isInitialized) {
            writeDataSource.close()
        }
        writeDb = null
        readDb = null
    }
}

/**
 * Выполняет транзакцию чтения на выделенном пуле чтения ([AppDispatchers.dbRead]).
 */
suspend fun <T> dbReadQuery(
    block: suspend Transaction.() -> T
): T = withContext(ServerDispatchers.dbRead) {
    suspendTransaction(db = DatabaseFactory.resolveReadDatabase()) {
        block()
    }
}

/**
 * Выполняет транзакцию записи на однопоточном пуле записи ([AppDispatchers.dbWrite]).
 * Для SQLite гарантирует последовательную запись без конфликтов [SQLITE_BUSY].
 */
suspend fun <T> dbWriteQuery(
    block: suspend Transaction.() -> T
): T = withContext(ServerDispatchers.dbWrite) {
    suspendTransaction(db = DatabaseFactory.resolveWriteDatabase()) {
        block()
    }
}

/**
 * Совместимый вызов транзакции БД: маршрутизируется в [dbWriteQuery] для сохранения гарантий сериализации записи.
 */
suspend fun <T> dbQuery(
    block: suspend Transaction.() -> T
): T = dbWriteQuery(block)
