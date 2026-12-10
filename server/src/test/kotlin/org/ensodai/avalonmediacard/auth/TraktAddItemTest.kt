package org.ensodai.avalonmediacard.auth

import app.moviebase.trakt.Trakt
import app.moviebase.trakt.model.TraktItemIds
import app.moviebase.trakt.model.TraktList
import app.moviebase.trakt.model.TraktListPrivacy
import app.moviebase.trakt.model.TraktSyncItems
import app.moviebase.trakt.model.TraktSyncMovie
import app.moviebase.trakt.model.TraktUserSlug
import io.ktor.client.plugins.auth.providers.BearerTokens
import kotlin.test.Ignore
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import org.ensodai.avalonmediacard.utils.EnvHelper

/**
 * Полный цикл: удалить список -> создать -> добавить фильм -> проверить что фильм есть.
 */
@Ignore
class TraktAddItemTest {

    private val clientId = EnvHelper.getEnv("TRAKT_CLIENT_ID") ?: ""
    private val accessToken = EnvHelper.getEnv("TRAKT_ACCESS_TOKEN") ?: ""
    private val testListName = "тест 3"
    private val testTmdbId = 238

    private fun createTrakt(): Trakt = Trakt {
        this.clientId = this@TraktAddItemTest.clientId
        userAuthentication {
            loadTokens {
                BearerTokens(accessToken, "")
            }
        }
    }

    private suspend fun cleanupExistingList(trakt: Trakt) {
        val existingLists = trakt.users.getLists(TraktUserSlug.ME)
        val existing = existingLists.find { it.name == testListName }
        existing?.ids?.slug?.let { slug ->
            trakt.users.deleteList(TraktUserSlug.ME, slug)
        }
    }

    @Test
    fun `полный цикл - создать список, добавить фильм, проверить`() = runBlocking {
        val trakt = createTrakt()
        cleanupExistingList(trakt)

        val newList = trakt.users.createList(
            TraktUserSlug.ME,
            TraktList(name = testListName, privacy = TraktListPrivacy.PRIVATE)
        )
        val listIdForApi = newList.ids?.trakt.toString()

        val syncItems = TraktSyncItems(
            movies = listOf(TraktSyncMovie(ids = TraktItemIds(tmdb = testTmdbId)))
        )
        trakt.users.addListItems(TraktUserSlug.ME, listIdForApi, syncItems)

        val items = trakt.users.getListItems(TraktUserSlug.ME, listIdForApi)
        val found = items.any { it.movie?.ids?.tmdb == testTmdbId }
        assertTrue(found, "Фильм The Godfather (tmdb=$testTmdbId) должен быть в списке '$testListName'")
    }
}
