package org.ensodai.avalonmediacard.service

import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import java.net.Authenticator
import java.net.InetAddress
import java.util.concurrent.ConcurrentHashMap
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNotSame
import kotlin.test.assertSame
import kotlinx.coroutines.runBlocking
import org.ensodai.avalonmediacard.contract.admin.ProxyType
import org.ensodai.avalonmediacard.contract.admin.TestTmdbProxyRequest
import org.ensodai.avalonmediacard.contract.admin.UpdatePluginProxyRequest
import org.ensodai.avalonmediacard.contract.admin.UpdateTmdbProxyRequest
import org.ensodai.avalonmediacard.contract.common.PluginId
import org.ensodai.avalonmediacard.repository.SystemSettingsRepository

private class InMemorySystemSettingsRepository : SystemSettingsRepository() {
    private val store = ConcurrentHashMap<String, String>()

    override suspend fun getSetting(key: String): String? = store[key]

    override suspend fun saveSetting(key: String, value: String) {
        store[key] = value
    }
}

class TmdbProxyServiceTest {

    @AfterTest
    fun tearDown() {
        ScopedProxyAuthenticator.clearAllForTest()
    }

    @Test
    fun disabledProxyReturnsDefaultClients() = runBlocking {
        val shared = HttpClient(OkHttp)
        val safe = HttpClient(OkHttp)
        val service = TmdbProxyService(InMemorySystemSettingsRepository(), shared, safe)
        try {
            assertSame(shared, service.getApiHttpClient())
            assertSame(safe, service.getImageHttpClient())
        } finally {
            service.invalidateClients()
            shared.close()
            safe.close()
        }
    }

    @Test
    fun scopedProxyRoutesOnlySelectedTargets() = runBlocking {
        val shared = HttpClient(OkHttp)
        val safe = HttpClient(OkHttp)
        val service = TmdbProxyService(InMemorySystemSettingsRepository(), shared, safe)
        try {
            service.saveProxySetting(
                UpdateTmdbProxyRequest(
                    isEnabled = true,
                    type = ProxyType.SOCKS5,
                    host = "127.0.0.1",
                    port = 1080,
                    proxyApi = true,
                    proxyImages = false
                )
            )
            assertNotSame(shared, service.getApiHttpClient())
            assertSame(safe, service.getImageHttpClient())

            service.saveProxySetting(
                UpdateTmdbProxyRequest(
                    isEnabled = true,
                    type = ProxyType.SOCKS5,
                    host = "127.0.0.1",
                    port = 1080,
                    proxyApi = false,
                    proxyImages = true
                )
            )
            assertSame(shared, service.getApiHttpClient())
            assertNotSame(safe, service.getImageHttpClient())
        } finally {
            service.invalidateClients()
            shared.close()
            safe.close()
        }
    }

    @Test
    fun testProxyValidatesScopeHostAndPort() = runBlocking {
        val shared = HttpClient(OkHttp)
        val safe = HttpClient(OkHttp)
        val service = TmdbProxyService(InMemorySystemSettingsRepository(), shared, safe)
        try {
            val noScope = service.testProxy(
                TestTmdbProxyRequest(
                    type = ProxyType.SOCKS5,
                    host = "127.0.0.1",
                    port = 1080,
                    proxyApi = false,
                    proxyImages = false
                )
            )
            assertFalse(noScope.success)

            val blankHost = service.testProxy(
                TestTmdbProxyRequest(type = ProxyType.HTTP, host = "   ", port = 8080)
            )
            assertFalse(blankHost.success)

            val badPort = service.testProxy(
                TestTmdbProxyRequest(type = ProxyType.HTTP, host = "127.0.0.1", port = 70_000)
            )
            assertFalse(badPort.success)
        } finally {
            shared.close()
            safe.close()
        }
    }

    @Test
    fun pluginProxyAndTmdbProxyDoNotCollideInSettingsOrAuthenticator() = runBlocking {
        val settings = InMemorySystemSettingsRepository()
        val shared = HttpClient(OkHttp)
        val safe = HttpClient(OkHttp)
        val pluginProxyService = PluginProxyService(settings, shared)
        val tmdbProxyService = TmdbProxyService(settings, shared, safe)
        try {
            pluginProxyService.saveProxySetting(
                UpdatePluginProxyRequest(
                    pluginId = PluginId.of("demo-plugin"),
                    isEnabled = true,
                    type = ProxyType.SOCKS5,
                    host = "127.0.0.1",
                    port = 1081,
                    username = "shared-user",
                    password = "shared-pass"
                )
            )
            tmdbProxyService.saveProxySetting(
                UpdateTmdbProxyRequest(
                    isEnabled = true,
                    type = ProxyType.SOCKS5,
                    host = "127.0.0.1",
                    port = 1081,
                    username = "shared-user",
                    password = "shared-pass",
                    proxyApi = true,
                    proxyImages = true
                )
            )

            // Disabling plugin proxy must leave TMDB proxy settings & SOCKS5 credentials intact
            pluginProxyService.saveProxySetting(
                UpdatePluginProxyRequest(
                    pluginId = PluginId.of("demo-plugin"),
                    isEnabled = false,
                    type = ProxyType.SOCKS5,
                    host = "127.0.0.1",
                    port = 1081
                )
            )

            val tmdbSetting = tmdbProxyService.getProxySetting()
            assertEquals(true, tmdbSetting.isEnabled)
            assertEquals("127.0.0.1", tmdbSetting.host)
            assertEquals(1081, tmdbSetting.port)

            val auth = Authenticator.requestPasswordAuthentication(
                "127.0.0.1",
                InetAddress.getByName("127.0.0.1"),
                1081,
                "SOCKS5",
                "SOCKS authentication",
                null
            )
            assertNotNull(auth)
            assertEquals("shared-user", auth.userName)
            assertEquals("shared-pass", String(auth.password))
        } finally {
            pluginProxyService.invalidateClient("demo-plugin")
            tmdbProxyService.invalidateClients()
            shared.close()
            safe.close()
        }
    }
}
