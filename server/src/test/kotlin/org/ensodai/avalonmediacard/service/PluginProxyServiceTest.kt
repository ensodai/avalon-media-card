package org.ensodai.avalonmediacard.service

import java.net.Authenticator
import java.net.InetAddress
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class PluginProxyServiceTest {

    @AfterTest
    fun tearDown() {
        ScopedProxyAuthenticator.clearAllForTest()
    }

    @Test
    fun testSanitizeHost() {
        assertEquals("192.168.1.100", ScopedProxyAuthenticator.sanitizeHost("socks5://192.168.1.100"))
        assertEquals("192.168.1.100", ScopedProxyAuthenticator.sanitizeHost("socks5h://192.168.1.100/"))
        assertEquals("proxy.example.com", ScopedProxyAuthenticator.sanitizeHost(" http://proxy.example.com:8080/ "))
    }

    @Test
    fun unregisteringPluginDoesNotRemoveTmdbCredentialsOnSameEndpoint() {
        ScopedProxyAuthenticator.register("plugin:torrserver", "127.0.0.1", 1080, "user1", "pass1")
        ScopedProxyAuthenticator.register("tmdb:proxy", "127.0.0.1", 1080, "user1", "pass1")

        ScopedProxyAuthenticator.unregister("plugin:torrserver")

        val auth = Authenticator.requestPasswordAuthentication(
            "127.0.0.1",
            InetAddress.getByName("127.0.0.1"),
            1080,
            "SOCKS5",
            "SOCKS authentication",
            null
        )
        assertNotNull(auth)
        assertEquals("user1", auth.userName)
        assertEquals("pass1", String(auth.password))

        ScopedProxyAuthenticator.unregister("tmdb:proxy")
        val afterBothRemoved = Authenticator.requestPasswordAuthentication(
            "127.0.0.1",
            InetAddress.getByName("127.0.0.1"),
            1080,
            "SOCKS5",
            "SOCKS authentication",
            null
        )
        assertNull(afterBothRemoved)
    }
}
