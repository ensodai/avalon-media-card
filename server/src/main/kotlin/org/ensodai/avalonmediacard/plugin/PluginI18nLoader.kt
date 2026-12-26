package org.ensodai.avalonmediacard.plugin

import java.io.File
import java.io.IOException
import java.util.jar.JarFile
import kotlinx.serialization.SerializationException
import org.ensodai.avalonmediacard.contract.common.ExternalApiJson
import org.ensodai.avalonmediacard.contract.i18n.EmptyPluginI18n
import org.ensodai.avalonmediacard.contract.i18n.MapPluginI18n
import org.ensodai.avalonmediacard.contract.i18n.PluginI18n
import org.slf4j.LoggerFactory

object PluginI18nLoader {

    private val logger = LoggerFactory.getLogger(PluginI18nLoader::class.java)
    private val json = ExternalApiJson
    private val commonLocaleCodes = listOf("en", "ru", "de", "es", "fr", "it", "zh", "ja", "uk", "pl", "pt", "tr")

    fun loadI18n(classLoader: ClassLoader, jarFile: File? = null): PluginI18n {
        val translations = mutableMapOf<String, MutableMap<String, String>>()
        if (jarFile != null && jarFile.exists() && jarFile.isFile) {
            loadFromJarFile(jarFile, translations)
        }
        loadFromClassLoader(classLoader, translations)

        return if (translations.isEmpty()) {
            EmptyPluginI18n
        } else {
            MapPluginI18n(translations, defaultLocale = "en")
        }
    }

    private fun loadFromJarFile(
        jarFile: File,
        translations: MutableMap<String, MutableMap<String, String>>
    ) {
        try {
            JarFile(jarFile).use { jar ->
                jar.entries().asSequence()
                    .filter { it.name.startsWith("i18n/") && it.name.endsWith(".json") }
                    .forEach { entry ->
                        val locale = entry.name.removePrefix("i18n/").removeSuffix(".json").lowercase()
                        jar.getInputStream(entry).use { stream ->
                            parseAndMerge(translations, locale, stream.bufferedReader().readText())
                        }
                    }
            }
        } catch (e: IOException) {
            logger.warn("Failed to read i18n from jar: {} ({})", jarFile.name, e.message)
        } catch (e: SecurityException) {
            logger.warn("Access denied reading i18n from jar: {} ({})", jarFile.name, e.message)
        }
    }

    private fun loadFromClassLoader(
        classLoader: ClassLoader,
        translations: MutableMap<String, MutableMap<String, String>>
    ) {
        for (lang in commonLocaleCodes) {
            try {
                classLoader.getResourceAsStream("i18n/$lang.json")?.use { stream ->
                    parseAndMerge(translations, lang, stream.bufferedReader().readText())
                }
            } catch (e: IOException) {
                logger.debug("Optional i18n resource 'i18n/{}.json' not loaded: {}", lang, e.message)
            }
        }
    }

    private fun parseAndMerge(
        target: MutableMap<String, MutableMap<String, String>>,
        locale: String,
        jsonContent: String
    ) {
        try {
            val map = json.decodeFromString<Map<String, String>>(jsonContent)
            target.getOrPut(locale) { mutableMapOf() }.putAll(map)
        } catch (e: SerializationException) {
            logger.warn("Failed to parse i18n JSON for locale '{}': {}", locale, e.message)
        } catch (e: IllegalArgumentException) {
            logger.warn("Invalid i18n JSON for locale '{}': {}", locale, e.message)
        }
    }
}
