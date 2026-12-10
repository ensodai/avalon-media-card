package org.ensodai.avalonmediacard.repository

import java.io.File
import java.nio.file.Files


/**
 * Создаёт уникальный временный файл SQLite для изоляции тестов репозиториев.
 */
internal fun createTempSqliteFile(prefix: String): File =
    Files.createTempFile(prefix, ".db").toFile()

/**
 * Удаляет временный файл SQLite и сопутствующие WAL/SHM файлы после теста.
 */
internal fun deleteSqliteFiles(dbFile: File) {
    dbFile.delete()
    File("${dbFile.absolutePath}-wal").delete()
    File("${dbFile.absolutePath}-shm").delete()
}
