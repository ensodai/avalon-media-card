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
import org.sqlite.SQLiteConfig


private const val DEFAULT_DB_URL = "jdbc:sqlite:avalon.db"
private const val DEFAULT_READ_POOL_SIZE = 10
private const val SQLITE_BUSY_TIMEOUT_MS = 30_000
private const val QUERY_TIMEOUT_SECONDS = 30
private const val SQLITE_INIT_SQL =
    "PRAGMA journal_mode=WAL; PRAGMA busy_timeout=30000; PRAGMA synchronous=NORMAL; PRAGMA foreign_keys=ON;"
private const val SQLITE_FLYWAY_INIT_SQL =
    "PRAGMA journal_mode=WAL; PRAGMA busy_timeout=30000; PRAGMA synchronous=NORMAL; PRAGMA foreign_keys=OFF;"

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
        if (::writeDataSource.isInitialized && !writeDataSource.isClosed) return

        val dbUrl = System.getenv("DB_URL") ?: DEFAULT_DB_URL
        isSqlite = dbUrl.startsWith("jdbc:sqlite:")
        val poolSize = System.getenv("DB_POOL_SIZE")?.toIntOrNull() ?: DEFAULT_READ_POOL_SIZE
        runFlywayMigrations(dbUrl = dbUrl, isSqlite = isSqlite)

        val dbConfig = DatabaseConfig { defaultQueryTimeout = QUERY_TIMEOUT_SECONDS }
        if (isSqlite) {
            initSqlitePools(dbUrl, poolSize, dbConfig)
        } else {
            initPostgresPool(dbUrl, poolSize, dbConfig)
        }

        transaction(writeDb) {
            verifyDatabaseSchemaAlignment()
            if (isSqlite) setupSqliteUpdatedAtTriggers()
        }
    }

    private fun initSqlitePools(dbUrl: String, poolSize: Int, dbConfig: DatabaseConfig) {
        writeDataSource = HikariDataSource(
            buildSqliteHikariConfig(poolName = "avalon-sqlite-write", dbUrl = dbUrl, maxPoolSize = 1, readOnly = false)
        )
        readDataSource = HikariDataSource(
            buildSqliteHikariConfig(
                poolName = "avalon-sqlite-read",
                dbUrl = dbUrl,
                maxPoolSize = poolSize,
                readOnly = true
            )
        )
        readDb = Database.connect(readDataSource, databaseConfig = dbConfig)
        writeDb = Database.connect(writeDataSource, databaseConfig = dbConfig)
    }

    private fun initPostgresPool(dbUrl: String, poolSize: Int, dbConfig: DatabaseConfig) {
        writeDataSource = HikariDataSource(buildPostgresHikariConfig(dbUrl = dbUrl, maxPoolSize = poolSize))
        readDataSource = writeDataSource
        val pgDb = Database.connect(writeDataSource, databaseConfig = dbConfig)
        writeDb = pgDb
        readDb = pgDb
    }

    private fun runFlywayMigrations(dbUrl: String, isSqlite: Boolean) {
        val flywayConfig = if (isSqlite) {
            buildSqliteHikariConfig(
                poolName = "avalon-flyway",
                dbUrl = dbUrl,
                maxPoolSize = 1,
                readOnly = false,
                enforceForeignKeys = false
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
        readOnly: Boolean,
        enforceForeignKeys: Boolean = true
    ): HikariConfig = HikariConfig().apply {
        this.poolName = poolName
        jdbcUrl = dbUrl
        driverClassName = "org.sqlite.JDBC"
        maximumPoolSize = maxPoolSize
        minimumIdle = 1
        isAutoCommit = true
        isReadOnly = readOnly
        connectionInitSql = if (enforceForeignKeys) SQLITE_INIT_SQL else SQLITE_FLYWAY_INIT_SQL
        dataSourceProperties = createSqliteProperties(readOnly = readOnly, enforceForeignKeys = enforceForeignKeys)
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

    private fun createSqliteProperties(
        readOnly: Boolean,
        enforceForeignKeys: Boolean = true
    ): Properties {
        val sqliteConfig = SQLiteConfig().apply {
            setJournalMode(SQLiteConfig.JournalMode.WAL)
            setSynchronous(SQLiteConfig.SynchronousMode.NORMAL)
            setBusyTimeout(SQLITE_BUSY_TIMEOUT_MS)
            enforceForeignKeys(enforceForeignKeys)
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
