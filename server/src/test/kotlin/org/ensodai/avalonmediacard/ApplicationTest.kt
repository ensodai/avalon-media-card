package org.ensodai.avalonmediacard

import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import io.ktor.server.testing.testApplication
import java.util.Base64
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import org.ensodai.avalonmediacard.contract.slot.SlotId
import org.ensodai.avalonmediacard.plugin.PluginManager
import org.ensodai.avalonmediacard.plugin.buildGlobalManifest
import org.koin.ktor.ext.getKoin

class ApplicationTest {

    @Test
    fun testRoot() = testApplication {
        application {
            module(isolatedKoin = true)
        }
        val response = client.get("/")
        assertEquals(HttpStatusCode.OK, response.status)
        assertEquals("Avalon Media Card Server API (RPC is running)", response.bodyAsText())
    }

    @Test
    fun testStreamProxyBase64UrlDecoding() {
        val rawUrl = "http://127.0.0.1:8090/stream/video.mp4?link=caf36855457a3ca63267f83822e54f0d7de5192f&index=1&play"
        val encodedUrl = Base64.getUrlEncoder().withoutPadding().encodeToString(rawUrl.toByteArray())
        val decoded = String(Base64.getUrlDecoder().decode(encodedUrl))
        assertEquals(rawUrl, decoded)
    }

    @Test
    fun testGlobalManifestHasPlayButtonsFromCore() = testApplication {
        var pluginManager: PluginManager? = null
        application {
            module(isolatedKoin = true)
            pluginManager = getKoin().get<PluginManager>()
        }
        client.get("/")
        val manifest = pluginManager!!.buildGlobalManifest(null)

        val movieDetailsManifest = manifest.screens["MovieDetails"]
        assertNotNull(movieDetailsManifest, "MovieDetails manifest should exist")
        assertTrue(
            movieDetailsManifest.slots.contains(SlotId.PlayButtons),
            "MovieDetails must contain PlayButtons slot declared by core"
        )
        assertTrue(
            movieDetailsManifest.layout.any {
                it.nodeId == "core" && it.slotId == SlotId.PlayButtons
            },
            "MovieDetails layout must have core PlayButtons layout node"
        )
    }
}
