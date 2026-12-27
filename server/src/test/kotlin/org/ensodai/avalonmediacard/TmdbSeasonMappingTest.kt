package org.ensodai.avalonmediacard

import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.serialization.kotlinx.json.json
import kotlin.test.Ignore
import kotlin.test.Test
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import org.ensodai.avalonmediacard.feature.catalog.infrastructure.TmdbApi
import org.ensodai.avalonmediacard.repository.SystemSettingsRepository
import org.ensodai.avalonmediacard.service.TmdbProxyService

@Ignore
class TmdbSeasonMappingTest {

    private fun createTmdbApi(): Pair<TmdbApi, HttpClient> {
        val httpClient = HttpClient(OkHttp) {
            install(HttpTimeout) {
                requestTimeoutMillis = 15000
                connectTimeoutMillis = 10000
                socketTimeoutMillis = 15000
            }
            install(ContentNegotiation) {
                json(
                    Json {
                        ignoreUnknownKeys = true
                        coerceInputValues = true
                    }
                )
            }
        }
        val fakeSettings = object : SystemSettingsRepository() {
            override suspend fun getSetting(key: String): String? = null
            override suspend fun saveSetting(key: String, value: String) {
                // Intentionally no-op in test fake
            }
        }
        return TmdbApi(TmdbProxyService(fakeSettings, httpClient, httpClient), fakeSettings) to httpClient
    }

    @Test
    fun testGetSeasonDetailsWithTvPrefix() = runBlocking {
        val (api, httpClient) = createTmdbApi()
        val seasonDetailsResult = api.getSeasonDetails("tv:94997", 1, "ru")
        println("Season episodes count for tv:94997: ${seasonDetailsResult?.episodes?.size}")
        httpClient.close()

        assertNotNull(seasonDetailsResult, "Season details must not be null")
        assertTrue(seasonDetailsResult.episodes.isNotEmpty(), "Episodes list must not be empty")
        assertTrue(seasonDetailsResult.episodes.first().name?.isNotBlank() == true, "Episode 1 name must not be blank")
    }

    @Test
    fun testGetSeasonDetailsForShow119051() = runBlocking {
        val (api, httpClient) = createTmdbApi()
        val movieDetails = api.getMovieDetails("tv:119051", language = "ru")
        println("MovieDetails for 119051: $movieDetails")
        val season1 = api.getSeasonDetails("tv:119051", 1, "ru")
        println("Season 1 episodes count for 119051: ${season1?.episodes?.size}")
        httpClient.close()
    }
}
