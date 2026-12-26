package org.ensodai.avalonmediacard.security

import java.nio.ByteBuffer
import java.security.GeneralSecurityException
import java.security.MessageDigest
import java.security.SecureRandom
import java.time.Instant
import java.util.Base64
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec
import kotlin.uuid.Uuid
import kotlin.uuid.toJavaUuid
import kotlin.uuid.toKotlinUuid
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.SerializationException
import org.ensodai.avalonmediacard.contract.common.ContractJson
import org.ensodai.avalonmediacard.contract.common.suspendRunCatching
import org.ensodai.avalonmediacard.contract.plugins.StreamType
import org.ensodai.avalonmediacard.repository.SystemSettingsRepository
import org.koin.core.annotation.Single
import org.slf4j.LoggerFactory

private const val AES_KEY_SIZE_BYTES = 32
private const val GCM_TAG_LENGTH_BITS = 128
private const val BITS_PER_BYTE = 8
private const val IV_LENGTH_BYTES = 12
private const val TOKEN_VERSION: Byte = 0x01
private const val DEFAULT_TOKEN_TTL_SECONDS = 86_400L
private const val USHORT_MASK = 0xFFFF
private const val PAYLOAD_FIXED_BYTES = 1 + 8 + 16 + 1 + 2 + 2 + 2

/**
 * Сервис криптографических Playback Tickets (AEAD AES-256-GCM).
 * Шифрует целевые медиа-ссылки и заголовки в компактные, защищенные от подделки токены URL.
 */
@Single
class StreamTokenService(
    private val systemSettingsRepository: SystemSettingsRepository
) {
    private val logger = LoggerFactory.getLogger(StreamTokenService::class.java)
    private val json = ContractJson

    private val secretKey: SecretKey by lazy {
        initSecretKey()
    }

    private fun initSecretKey(): SecretKey {
        val envSecret = System.getenv("STREAM_PROXY_SECRET")?.takeIf { it.isNotBlank() }
        val rawKey = if (envSecret != null) {
            val keyBytes = envSecret.toByteArray(Charsets.UTF_8)
            if (keyBytes.size == AES_KEY_SIZE_BYTES) {
                keyBytes
            } else {
                MessageDigest.getInstance("SHA-256").digest(keyBytes)
            }
        } else {
            loadOrCreatePersistedKey()
        }
        return SecretKeySpec(rawKey, "AES")
    }

    private fun loadOrCreatePersistedKey(): ByteArray {
        val stored = runBlocking {
            suspendRunCatching {
                systemSettingsRepository.getSetting("system:stream_proxy_secret")
            }.getOrElse { e ->
                logger.debug("Failed to read stored stream secret: {}", e.message)
                null
            }
        }
        if (!stored.isNullOrBlank()) {
            return Base64.getDecoder().decode(stored)
        }
        val generated = ByteArray(AES_KEY_SIZE_BYTES).apply { SecureRandom().nextBytes(this) }
        runBlocking {
            suspendRunCatching {
                val encoded = Base64.getEncoder().encodeToString(generated)
                systemSettingsRepository.saveSetting("system:stream_proxy_secret", encoded)
            }.onFailure { e ->
                logger.debug("Failed to persist generated stream secret: {}", e.message)
            }
        }
        return generated
    }

    data class TokenPayload(
        val targetUrl: String,
        val userId: Uuid?,
        val flags: Byte,
        val headers: Map<String, String>,
        val authHeader: String?
    )

    /**
     * Генерирует зашифрованный AES-256-GCM токен для медиа-ресурса.
     */
    fun generateToken(
        targetUrl: String,
        userId: Uuid?,
        flags: Byte = 0x00,
        headers: Map<String, String> = emptyMap(),
        authHeader: String? = null,
        ttlSeconds: Long = DEFAULT_TOKEN_TTL_SECONDS
    ): String {
        val expiresAt = Instant.now().epochSecond + ttlSeconds
        val urlBytes = targetUrl.toByteArray(Charsets.UTF_8)
        val headersJsonBytes = if (headers.isNotEmpty()) {
            json.encodeToString(headers).toByteArray(Charsets.UTF_8)
        } else {
            ByteArray(0)
        }
        val authBytes = authHeader?.toByteArray(Charsets.UTF_8) ?: ByteArray(0)

        val javaUuid = userId?.toJavaUuid()
        val payloadLength = PAYLOAD_FIXED_BYTES + urlBytes.size + headersJsonBytes.size + authBytes.size
        val payload = ByteBuffer.allocate(payloadLength)
            .put(TOKEN_VERSION)
            .putLong(expiresAt)
            .putLong(javaUuid?.mostSignificantBits ?: 0L)
            .putLong(javaUuid?.leastSignificantBits ?: 0L)
            .put(flags)
            .putShort(urlBytes.size.toShort())
            .put(urlBytes)
            .putShort(headersJsonBytes.size.toShort())
            .put(headersJsonBytes)
            .putShort(authBytes.size.toShort())
            .put(authBytes)
            .array()

        val iv = ByteArray(IV_LENGTH_BYTES).apply { SecureRandom().nextBytes(this) }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, secretKey, GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv))
        val ciphertext = cipher.doFinal(payload)

        val combined = ByteBuffer.allocate(iv.size + ciphertext.size)
            .put(iv)
            .put(ciphertext)
            .array()

        return Base64.getUrlEncoder().withoutPadding().encodeToString(combined)
    }

    /**
     * Расшифровывает и валидирует срок жизни токена. Возвращает null при любой ошибке или истечении срока.
     */
    fun decryptAndValidate(tokenStr: String): TokenPayload? {
        val minTokenBytes = IV_LENGTH_BYTES + (GCM_TAG_LENGTH_BITS / BITS_PER_BYTE)
        return try {
            val decoded = Base64.getUrlDecoder().decode(tokenStr)
            if (decoded.size <= minTokenBytes) {
                null
            } else {
                val iv = decoded.copyOfRange(0, IV_LENGTH_BYTES)
                val ciphertext = decoded.copyOfRange(IV_LENGTH_BYTES, decoded.size)
                val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv))
                decodePayloadBuffer(ByteBuffer.wrap(cipher.doFinal(ciphertext)))
            }
        } catch (e: GeneralSecurityException) {
            logger.debug("Playback ticket validation failed: {}", e.message)
            null
        } catch (e: IllegalArgumentException) {
            logger.debug("Playback ticket payload invalid: {}", e.message)
            null
        } catch (e: java.nio.BufferUnderflowException) {
            logger.debug("Playback ticket truncated: {}", e.message)
            null
        }
    }

    private fun decodePayloadBuffer(buffer: ByteBuffer): TokenPayload? {
        val versionOk = buffer.get() == TOKEN_VERSION
        val expiresAt = buffer.long
        val now = Instant.now().epochSecond
        if (!versionOk || now > expiresAt) {
            if (versionOk) logger.debug("Playback ticket expired: now={}, expiresAt={}", now, expiresAt)
            return null
        }

        val mostSig = buffer.long
        val leastSig = buffer.long
        val userId = if (mostSig != 0L || leastSig != 0L) UUID(mostSig, leastSig).toKotlinUuid() else null
        val flags = buffer.get()
        val targetUrl = String(readLengthPrefixedBytes(buffer), Charsets.UTF_8)
        val headers = decodeHeadersSafe(readLengthPrefixedBytes(buffer))
        val authBytes = readLengthPrefixedBytes(buffer)
        val authHeader = if (authBytes.isNotEmpty()) String(authBytes, Charsets.UTF_8) else null

        return TokenPayload(
            targetUrl = targetUrl,
            userId = userId,
            flags = flags,
            headers = headers,
            authHeader = authHeader
        )
    }

    private fun readLengthPrefixedBytes(buffer: ByteBuffer): ByteArray {
        val len = buffer.short.toInt() and USHORT_MASK
        return if (len > 0) ByteArray(len).also { buffer.get(it) } else ByteArray(0)
    }

    private fun decodeHeadersSafe(headersBytes: ByteArray): Map<String, String> {
        if (headersBytes.isEmpty()) return emptyMap()
        return try {
            json.decodeFromString<Map<String, String>>(String(headersBytes, Charsets.UTF_8))
        } catch (e: SerializationException) {
            logger.debug("Failed to decode ticket headers: {}", e.message)
            emptyMap()
        } catch (e: IllegalArgumentException) {
            logger.debug("Invalid ticket headers: {}", e.message)
            emptyMap()
        }
    }

    data class WrapUrlOptions(
        val filename: String? = null,
        val streamType: StreamType? = null,
        val headers: Map<String, String> = emptyMap(),
        val authHeader: String? = null,
        val ttlSeconds: Long = DEFAULT_TOKEN_TTL_SECONDS
    )

    /**
     * Оборачивает URL в защищенный путь стриминг-прокси.
     */
    fun wrapUrl(
        targetUrl: String,
        userId: Uuid?,
        options: WrapUrlOptions = WrapUrlOptions()
    ): String {
        val token = generateToken(
            targetUrl = targetUrl,
            userId = userId,
            headers = options.headers,
            authHeader = options.authHeader,
            ttlSeconds = options.ttlSeconds
        )
        val name = options.filename ?: resolveStreamFilename(targetUrl, options.streamType)
        val gstSuffix = if (targetUrl.contains("/gst/")) "?gst=true" else ""
        return "/api/stream-proxy/$token/$name$gstSuffix"
    }

    private fun resolveStreamFilename(targetUrl: String, streamType: StreamType?): String {
        val isHls = streamType == StreamType.Hls ||
            listOf(".m3u8", "format=m3u8", "m3u8=", "/hls", "/balancer").any {
                targetUrl.contains(it, ignoreCase = true)
            }
        val isDash = targetUrl.contains(".mpd", ignoreCase = true) || targetUrl.contains("/dash", ignoreCase = true)
        val isTs = targetUrl.contains(".ts", ignoreCase = true) || targetUrl.contains("format=ts", ignoreCase = true)

        return when {
            isHls -> "playlist.m3u8"
            isDash -> "manifest.mpd"
            isTs -> "segment.ts"
            else -> "video.mp4"
        }
    }
}
