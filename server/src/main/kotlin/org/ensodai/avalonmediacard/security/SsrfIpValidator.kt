package org.ensodai.avalonmediacard.security

import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress

private const val BITS_PER_BYTE = 8
private const val BYTE_MASK = 0xFF
private const val SHIFTED_BYTE_MASK = 0xFF00
private const val IPV4_MAPPED_PREFIX_BITS = 96
private const val IPV4_MAPPED_START_BYTE = 12
private const val IPV4_MAPPED_END_BYTE = 16
private const val IPV6_ULA_PREFIX_BITS = 7
private const val IPV6_LINK_LOCAL_PREFIX_BITS = 10
private const val IPV4_FULL_PREFIX_BITS = 32
private const val PREFIX_LEN_4 = 4
private const val PREFIX_LEN_8 = 8
private const val PREFIX_LEN_10 = 10
private const val PREFIX_LEN_12 = 12
private const val PREFIX_LEN_15 = 15
private const val PREFIX_LEN_16 = 16
private const val OCTET_10: Byte = 10
private const val OCTET_16: Byte = 16
private const val OCTET_18: Byte = 18
private const val OCTET_64: Byte = 64
private const val OCTET_100: Byte = 100
private const val OCTET_127: Byte = 127
private const val OCTET_128 = 128
private const val OCTET_168 = 168
private const val OCTET_169 = 169
private const val OCTET_172 = 172
private const val OCTET_192 = 192
private const val OCTET_198 = 198
private const val OCTET_224 = 224
private const val OCTET_240 = 240
private const val OCTET_252 = 252
private const val OCTET_254 = 254
private const val OCTET_255 = 255

/**
 * Валидатор IP-адресов, реализующий бинарное побитовое сравнение с CIDR-масками.
 * Защищает от SSRF, обращений к Bogon IPs, Cloud Metadata (169.254.169.254), Loopback и интранету.
 */
object SsrfIpValidator {

    private val ipv4MappedPrefix = byteArrayOf(
        0, 0, 0, 0, 0, 0, 0, 0, 0, 0, OCTET_255.toByte(), OCTET_255.toByte()
    )
    private val ipv6UlaPrefix = byteArrayOf(OCTET_252.toByte(), 0)
    private val ipv6LinkLocalPrefix = byteArrayOf(OCTET_254.toByte(), OCTET_128.toByte())

    // Таблица блокируемых IPv4 подсетей (RFC 1918, RFC 5735, RFC 3927, Bogon)
    private val blockedIpv4Cidrs: List<Pair<ByteArray, Int>> = listOf(
        byteArrayOf(0, 0, 0, 0) to PREFIX_LEN_8,
        byteArrayOf(OCTET_10, 0, 0, 0) to PREFIX_LEN_8,
        byteArrayOf(OCTET_100, OCTET_64, 0, 0) to PREFIX_LEN_10,
        byteArrayOf(OCTET_127, 0, 0, 0) to PREFIX_LEN_8,
        byteArrayOf(OCTET_169.toByte(), OCTET_254.toByte(), 0, 0) to PREFIX_LEN_16,
        byteArrayOf(OCTET_172.toByte(), OCTET_16, 0, 0) to PREFIX_LEN_12,
        byteArrayOf(OCTET_192.toByte(), OCTET_168.toByte(), 0, 0) to PREFIX_LEN_16,
        byteArrayOf(OCTET_198.toByte(), OCTET_18, 0, 0) to PREFIX_LEN_15,
        byteArrayOf(OCTET_224.toByte(), 0, 0, 0) to PREFIX_LEN_4,
        byteArrayOf(OCTET_240.toByte(), 0, 0, 0) to PREFIX_LEN_4,
        byteArrayOf(
            OCTET_255.toByte(),
            OCTET_255.toByte(),
            OCTET_255.toByte(),
            OCTET_255.toByte()
        ) to IPV4_FULL_PREFIX_BITS
    )

    /**
     * Проверяет, является ли IP-адрес публичным и безопасным для исходящего прокси-запроса.
     */
    fun isAllowed(inetAddress: InetAddress): Boolean {
        if (isJvmSpecialAddress(inetAddress)) return false

        val addressBytes = inetAddress.address
        return if (inetAddress is Inet4Address) {
            blockedIpv4Cidrs.none { (subnet, prefix) -> matchBytes(addressBytes, subnet, prefix) }
        } else if (inetAddress is Inet6Address) {
            isAllowedIpv6(inetAddress, addressBytes)
        } else {
            true
        }
    }

    private fun isJvmSpecialAddress(inetAddress: InetAddress): Boolean =
        inetAddress.isAnyLocalAddress ||
            inetAddress.isLoopbackAddress ||
            inetAddress.isLinkLocalAddress ||
            inetAddress.isSiteLocalAddress ||
            inetAddress.isMulticastAddress

    private fun isAllowedIpv6(inet6Address: Inet6Address, addressBytes: ByteArray): Boolean {
        val blockedByPrefix = inet6Address.isIPv4CompatibleAddress ||
            matchBytes(addressBytes, ipv6UlaPrefix, IPV6_ULA_PREFIX_BITS) ||
            matchBytes(addressBytes, ipv6LinkLocalPrefix, IPV6_LINK_LOCAL_PREFIX_BITS)

        return when {
            blockedByPrefix -> false
            matchBytes(addressBytes, ipv4MappedPrefix, IPV4_MAPPED_PREFIX_BITS) -> {
                val ipv4Part = addressBytes.copyOfRange(IPV4_MAPPED_START_BYTE, IPV4_MAPPED_END_BYTE)
                isAllowed(InetAddress.getByAddress(ipv4Part))
            }
            else -> true
        }
    }

    private fun matchBytes(raw: ByteArray, subnet: ByteArray, prefix: Int): Boolean {
        var bits = prefix
        var byteIndex = 0
        var matched = true

        while (bits >= BITS_PER_BYTE && matched) {
            matched = raw[byteIndex] == subnet[byteIndex]
            byteIndex++
            bits -= BITS_PER_BYTE
        }

        if (matched && bits > 0) {
            val mask = (SHIFTED_BYTE_MASK shr bits) and BYTE_MASK
            matched = (raw[byteIndex].toInt() and mask) == (subnet[byteIndex].toInt() and mask)
        }
        return matched
    }
}
