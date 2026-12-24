package org.ensodai.avalonmediacard.core.player

import android.content.Context
import android.util.Base64
import org.ensodai.avalonmediacard.contract.logging.AppLogging
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.security.GeneralSecurityException
import java.security.KeyStore
import java.security.cert.X509Certificate

internal object MpvAssetExtractor {

    private const val HEADER_SIZE_BYTES = 12
    private const val TABLE_ENTRY_SIZE = 16
    private const val TAG_LENGTH = 4
    private const val TABLE_NAME_HEADER_SIZE = 6
    private const val NAME_RECORD_SIZE = 12
    private const val NAME_ID_FONT_FAMILY = 1
    private const val PLATFORM_MAC = 0
    private const val PLATFORM_WINDOWS = 3
    private const val WINDOWS_ENGLISH_LANG_ID = 0x0409
    private const val NUM_TABLES_OFFSET = 4
    private const val TABLE_OFFSET_FIELD_OFFSET = 8
    private const val RECORD_COUNT_OFFSET = 2
    private const val STRING_OFFSET_FIELD_OFFSET = 4
    private const val RECORD_LANG_OFFSET = 4
    private const val RECORD_NAME_ID_OFFSET = 6
    private const val RECORD_LENGTH_OFFSET = 8
    private const val RECORD_STR_OFFSET = 10
    private const val BYTE_MASK = 0xFF
    private const val SHIFT_8 = 8
    private const val SHIFT_16 = 16
    private const val SHIFT_24 = 24
    private const val INT32_OFFSET_1 = 1
    private const val INT32_OFFSET_2 = 2
    private const val INT32_OFFSET_3 = 3

    private val logger = AppLogging.logger("MpvEnvironmentHelper")

    fun setupFontsAndCerts(context: Context): String {
        var detectedFamilyName: String? = null
        try {
            val fontsDir = File(context.filesDir, "fonts").apply { if (!exists()) mkdirs() }
            val primaryFont = File(fontsDir, "subfont.ttf")
            extractBundledFont(context, primaryFont, "subfont.ttf")
            extractBundledFont(context, File(fontsDir, "subfont_bold.ttf"), "subfont_bold.ttf")
            if (primaryFont.exists()) {
                detectedFamilyName = readTtfFamilyName(primaryFont)
            }
            val certFile = File(context.filesDir, "cacert.pem")
            if (!certFile.exists() || certFile.length() == 0L) {
                exportCombinedCertificates(context, certFile)
            }
        } catch (e: IOException) {
            logger.e(e) { "Failed to setup fonts or certs" }
        }
        return detectedFamilyName ?: "sans-serif"
    }

    private fun extractBundledFont(context: Context, destFile: File, assetName: String) {
        if (destFile.exists() && destFile.length() > 0L) return
        context.assets.open(assetName).use { input ->
            FileOutputStream(destFile).use { output -> input.copyTo(output) }
        }
        logger.d { "Extracted $assetName to fonts directory" }
    }

    private fun readTtfFamilyName(file: File): String? = try {
        val bytes = file.readBytes()
        val nameOffset = if (bytes.size >= HEADER_SIZE_BYTES) findNameTableOffset(bytes) else 0
        if (nameOffset > 0 && nameOffset + TABLE_NAME_HEADER_SIZE <= bytes.size) {
            parseNameTableRecords(bytes, nameOffset)
        } else {
            null
        }
    } catch (e: IOException) {
        logger.w(e) { "Failed to parse TTF font family name" }
        null
    }

    private fun findNameTableOffset(bytes: ByteArray): Int {
        val numTables = readUInt16(bytes, NUM_TABLES_OFFSET)
        for (i in 0 until numTables) {
            val headerOffset = HEADER_SIZE_BYTES + i * TABLE_ENTRY_SIZE
            if (headerOffset + TABLE_ENTRY_SIZE > bytes.size) break
            val tag = String(bytes, headerOffset, TAG_LENGTH, Charsets.US_ASCII)
            if (tag == "name") {
                return readUInt32(bytes, headerOffset + TABLE_OFFSET_FIELD_OFFSET)
            }
        }
        return 0
    }

    private fun parseNameTableRecords(bytes: ByteArray, nameOffset: Int): String? {
        val count = readUInt16(bytes, nameOffset + RECORD_COUNT_OFFSET)
        val strOffset = readUInt16(bytes, nameOffset + STRING_OFFSET_FIELD_OFFSET)
        var fallbackName: String? = null
        var index = 0
        while (index < count) {
            val recordOffset = nameOffset + TABLE_NAME_HEADER_SIZE + index * NAME_RECORD_SIZE
            if (recordOffset + NAME_RECORD_SIZE > bytes.size) break
            val parsed = decodeFontNameRecord(bytes, nameOffset, strOffset, recordOffset)
            if (parsed != null) {
                if (parsed.second) return parsed.first
                fallbackName = parsed.first
            }
            index++
        }
        return fallbackName
    }

    private fun decodeFontNameRecord(
        bytes: ByteArray,
        nameOffset: Int,
        strOffset: Int,
        recordOffset: Int
    ): Pair<String, Boolean>? {
        val isFamilyRecord =
            readUInt16(bytes, recordOffset + RECORD_NAME_ID_OFFSET) == NAME_ID_FONT_FAMILY
        val strStart = nameOffset + strOffset + readUInt16(bytes, recordOffset + RECORD_STR_OFFSET)
        val length = readUInt16(bytes, recordOffset + RECORD_LENGTH_OFFSET)
        val platformId = readUInt16(bytes, recordOffset)
        val languageId = readUInt16(bytes, recordOffset + RECORD_LANG_OFFSET)
        val validName = if (isFamilyRecord && strStart + length <= bytes.size) {
            val charset =
                if (platformId == PLATFORM_WINDOWS || platformId == PLATFORM_MAC) {
                    Charsets.UTF_16BE
                } else {
                    Charsets.UTF_8
                }
            String(bytes, strStart, length, charset).takeIf { it.isNotBlank() }
        } else {
            null
        }
        val isPreferred = platformId == PLATFORM_WINDOWS && languageId == WINDOWS_ENGLISH_LANG_ID
        return validName?.let { it to isPreferred }
    }

    private fun readUInt16(bytes: ByteArray, offset: Int): Int =
        ((bytes[offset].toInt() and BYTE_MASK) shl SHIFT_8) or
            (bytes[offset + 1].toInt() and BYTE_MASK)

    private fun readUInt32(bytes: ByteArray, offset: Int): Int =
        ((bytes[offset].toInt() and BYTE_MASK) shl SHIFT_24) or
            ((bytes[offset + INT32_OFFSET_1].toInt() and BYTE_MASK) shl SHIFT_16) or
            ((bytes[offset + INT32_OFFSET_2].toInt() and BYTE_MASK) shl SHIFT_8) or
            (bytes[offset + INT32_OFFSET_3].toInt() and BYTE_MASK)

    private fun exportCombinedCertificates(context: Context, destFile: File) {
        try {
            val pemBuilder = StringBuilder()
            runCatchingMozillaBundle(context, pemBuilder)
            val keyStore = KeyStore.getInstance("AndroidCAStore").apply { load(null, null) }
            val aliases = keyStore.aliases()
            var count = 0
            while (aliases.hasMoreElements()) {
                val cert = keyStore.getCertificate(aliases.nextElement()) as? X509Certificate
                    ?: continue
                pemBuilder.append("-----BEGIN CERTIFICATE-----\n")
                pemBuilder.append(Base64.encodeToString(cert.encoded, Base64.DEFAULT))
                pemBuilder.append("-----END CERTIFICATE-----\n")
                count++
            }
            destFile.writeText(pemBuilder.toString())
            logger.d { "Exported $count Android system CAs to ${destFile.path}" }
        } catch (e: IOException) {
            logger.e(e) { "Failed to export combined TLS certificates" }
        } catch (e: GeneralSecurityException) {
            logger.e(e) { "Failed to export combined TLS certificates" }
        }
    }

    private fun runCatchingMozillaBundle(context: Context, pemBuilder: StringBuilder) {
        try {
            context.assets.open("cacert.pem").bufferedReader().use {
                pemBuilder.append(it.readText()).append("\n")
            }
        } catch (e: IOException) {
            logger.w(e) { "cacert.pem not found in assets, using system CAs only" }
        }
    }
}
