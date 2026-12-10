package org.ensodai.avalonmediacard.database

import org.jetbrains.exposed.v1.jdbc.transactions.TransactionManager
import org.jetbrains.exposed.v1.migration.jdbc.MigrationUtils
import org.slf4j.LoggerFactory

private val schemaLogger = LoggerFactory.getLogger("DatabaseSchemaSupport")

internal fun verifyDatabaseSchemaAlignment() {
    val createStatements = MigrationUtils.statementsRequiredForDatabaseMigration(*AllDatabaseTables)
    val dropStatements = MigrationUtils.dropUnmappedColumnsStatements(*AllDatabaseTables)
    val criticalStatements = (createStatements + dropStatements)
        .filter { it.startsWith("CREATE ") || it.startsWith("ALTER ") }

    if (criticalStatements.isNotEmpty()) {
        val errorMsg =
            "Критическая ошибка старта: Схема БД (Flyway) не совпадает с кодом (Exposed Table)! " +
                "Отсутствуют миграции для:\n" +
                criticalStatements.joinToString("\n")
        schemaLogger.error(errorMsg)
        throw IllegalStateException(errorMsg)
    }
}

internal fun setupSqliteUpdatedAtTriggers() {
    val existingTriggers = queryExistingTriggers()
    val tables = queryUserTableNames()
    tables.forEach { table ->
        val triggerName = "trg_update_${table}_updated_at"
        if (triggerName !in existingTriggers) {
            ensureTableUpdatedAtTrigger(table, triggerName)
        }
    }
}

private fun queryExistingTriggers(): Set<String> {
    val triggers = mutableSetOf<String>()
    TransactionManager.current().exec("SELECT name FROM sqlite_master WHERE type='trigger';") { rs ->
        while (rs.next()) triggers.add(rs.getString("name"))
    }
    return triggers
}

private fun queryUserTableNames(): List<String> {
    val tables = mutableListOf<String>()
    val sql =
        "SELECT name FROM sqlite_master WHERE type='table' " +
            "AND name NOT LIKE 'sqlite_%' AND name NOT LIKE 'flyway_%';"
    TransactionManager.current().exec(sql) { rs ->
        while (rs.next()) tables.add(rs.getString("name"))
    }
    return tables
}

private fun ensureTableUpdatedAtTrigger(table: String, triggerName: String) {
    var hasUpdatedAt = false
    var pkColumn = "id"
    TransactionManager.current().exec("PRAGMA table_info($table);") { rs ->
        while (rs.next()) {
            val columnName = rs.getString("name")
            if (columnName == "updated_at") hasUpdatedAt = true
            if (rs.getInt("pk") > 0) pkColumn = columnName
        }
    }
    if (!hasUpdatedAt) return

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
