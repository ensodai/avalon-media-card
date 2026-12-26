package org.ensodai.avalonmediacard.utils

import java.io.File
import java.io.IOException
import org.slf4j.LoggerFactory

private const val MAX_PARENT_SEARCH_DEPTH = 4

object EnvHelper {
    private val logger = LoggerFactory.getLogger(EnvHelper::class.java)

    fun getEnv(key: String): String? {
        val direct = System.getenv(key)
        return direct ?: findInAncestors(key)
    }

    private fun findInAncestors(key: String): String? {
        var resolved: String? = null
        try {
            var dir: File? = File(".").absoluteFile
            var step = 0
            while (dir != null && step <= MAX_PARENT_SEARCH_DEPTH && resolved == null) {
                val file = File(dir, ".env")
                if (file.exists()) {
                    resolved = readKeyFromEnvFile(file, key)
                }
                dir = dir.parentFile
                step++
            }
        } catch (e: IOException) {
            logger.debug("Optional .env lookup failed for {}: {}", key, e.message)
        } catch (e: SecurityException) {
            logger.debug("Optional .env lookup denied for {}: {}", key, e.message)
        }
        return resolved
    }

    private fun readKeyFromEnvFile(file: File, key: String): String? {
        file.readLines().forEach { line ->
            val parts = line.split("=", limit = 2)
            if (parts.size == 2 && parts[0].trim() == key) {
                return parts[1].trim().removeSurrounding("\"").removeSurrounding("'")
            }
        }
        return null
    }
}
