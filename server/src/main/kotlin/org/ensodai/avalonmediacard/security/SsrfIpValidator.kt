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

/**
 * Валидатор IP-адресов, реализующий бинарное побитовое сравнение с CIDR-масками.
 * Защищает от SSRF, обращений к Bogon IPs, Cloud Metadata (169.254.169.254), Loopback и интранету.
 */
object SsrfIpValidator {

    private val ipv4MappedPrefix = byteArrayOf(0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 255.toByte(), 255.toByte())
    private val ipv6UlaPrefix = byteArrayOf(252.toByte(), 0)
    private val ipv6LinkLocalPrefix = byteArrayOf(254.toByte(), 128.toByte())

    // Таблица блокируемых IPv4 подсетей (RFC 1918, RFC 5735, RFC 3927, Bogon)
    private val blockedIpv4Cidrs: List<Pair<ByteArray, Int>> = listOf(
        byteArrayOf(0, 0, 0, 0) to 8,                                         // "This" network (0.0.0.0/8)
        byteArrayOf(10, 0, 0, 0) to 8,                                        // Private-use (10.0.0.0/8)
        byteArrayOf(100, 64, 0, 0) to 10,                                     // Carrier-grade NAT (100.64.0.0/10)
        byteArrayOf(127, 0, 0, 0) to 8,                                       // Loopback (127.0.0.0/8)
        byteArrayOf(169.toByte(), 254.toByte(), 0, 0) to 16,                  // Link-local & Metadata (169.254.0.0/16)
        byteArrayOf(172.toByte(), 16, 0, 0) to 12,                            // Private-use (172.16.0.0/12)
        byteArrayOf(192.toByte(), 168.toByte(), 0, 0) to 16,                  // Private-use (192.168.0.0/16)
        byteArrayOf(198.toByte(), 18, 0, 0) to 15,                            // Benchmark testing (198.18.0.0/15)
        byteArrayOf(224.toByte(), 0, 0, 0) to 4,                              // Multicast (224.0.0.0/4)
        byteArrayOf(240.toByte(), 0, 0, 0) to 4,                              // Future use / Reserved (240.0.0.0/4)
        byteArrayOf(255.toByte(), 255.toByte(), 255.toByte(), 255.toByte()) to 32 // Broadcast
    )

    /**
     * Проверяет, является ли IP-адрес публичным и безопасным для исходящего прокси-запроса.
     */
    fun isAllowed(inetAddress: InetAddress): Boolean {
        if (isJvmSpecialAddress(inetAddress)) return false

        val addressBytes = inetAddress.address
        return when (inetAddress) {
            is Inet4Address -> blockedIpv4Cidrs.none { (subnet, prefix) -> matchBytes(addressBytes, subnet, prefix) }
            is Inet6Address -> isAllowedIpv6(inetAddress, addressBytes)
            else -> true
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
