@file:Suppress("DEPRECATION")

package org.ensodai.avalonmediacard.auth

import app.moviebase.trakt.Trakt
import app.moviebase.trakt.model.TraktUserSlug
import io.ktor.client.HttpClient
import io.ktor.client.plugins.auth.providers.BearerTokens
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.contentType
import kotlinx.coroutines.CancellationException
import org.ensodai.avalonmediacard.repository.UserExternalAuthRepository
import org.ensodai.avalonmediacard.utils.EnvHelper
import org.slf4j.LoggerFactory

private const val TRAKT_HTTP_OK_MIN = 200
private const val TRAKT_HTTP_OK_MAX = 299

@Deprecated("Unused Trakt OAuth stub; disabled and excluded from Koin DI.")
class TraktOAuthProvider(
    private val client: HttpClient,
    @Suppress("UNUSED_PARAMETER") userExternalAuthRepository: UserExternalAuthRepository
) : OAuthProvider {
    private val logger = LoggerFactory.getLogger(TraktOAuthProvider::class.java)

    override val serviceName: String = "trakt"
    override val displayName: String = "Trakt.tv"
    override val description: String =
        "Синхронизируйте историю просмотров, прогресс воспроизведения и ваши оценки фильмов и сериалов."

    private val clientId: String
        get() = EnvHelper.getEnv("TRAKT_CLIENT_ID").orEmpty()

    private val clientSecret: String
        get() = EnvHelper.getEnv("TRAKT_CLIENT_SECRET").orEmpty()

    private val redirectUri: String
        get() = EnvHelper.getEnv("TRAKT_REDIRECT_URI") ?: "http://localhost:8081"

    override fun getAuthUrl(state: String): String =
        "https://trakt.tv/oauth/authorize?response_type=code&client_id=$clientId" +
            "&redirect_uri=$redirectUri&state=$state"

    override suspend fun exchangeCode(code: String): TokenResponse =
        executeTokenRequest("exchange Trakt OAuth code") { trakt ->
            val response = trakt.auth.requestAccessToken(redirectUri, code)
            toTokenResponse(response.accessToken, response.refreshToken, response.expiresIn)
        }

    override suspend fun refreshToken(refreshToken: String): TokenResponse =
        executeTokenRequest("refresh Trakt token") { trakt ->
            val response = trakt.auth.requestRefreshToken(redirectUri, refreshToken)
            toTokenResponse(response.accessToken, response.refreshToken, response.expiresIn)
        }

    private fun toTokenResponse(accessToken: String?, refreshToken: String?, expiresIn: Int?): TokenResponse {
        val validToken = checkNotNull(accessToken) { "AccessToken is null in response" }
        return TokenResponse(
            accessToken = validToken,
            refreshToken = refreshToken.orEmpty(),
            expiresIn = expiresIn?.toLong() ?: 0L
        )
    }

    private suspend fun executeTokenRequest(
        action: String,
        request: suspend (Trakt) -> TokenResponse
    ): TokenResponse {
        val trakt = Trakt {
            clientId = this@TraktOAuthProvider.clientId
            clientSecret = this@TraktOAuthProvider.clientSecret
        }
        return try {
            request(trakt)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logger.error("Failed to $action", e)
            throw IllegalStateException("Failed to $action", e)
        }
    }

    override suspend fun getUserProfile(accessToken: String): String? {
        val trakt = Trakt {
            clientId = this@TraktOAuthProvider.clientId
            userAuthentication {
                loadTokens { BearerTokens(accessToken, "") }
            }
        }
        return try {
            trakt.users.getProfile(TraktUserSlug.ME).userName
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logger.error("Failed to fetch user profile", e)
            null
        }
    }

    override suspend fun revokeToken(accessToken: String): Boolean {
        return try {
            val response = client.post("https://api.trakt.tv/oauth/revoke") {
                contentType(ContentType.Application.Json)
                setBody(
                    mapOf(
                        "token" to accessToken,
                        "client_id" to clientId,
                        "client_secret" to clientSecret
                    )
                )
            }
            response.status.value in TRAKT_HTTP_OK_MIN..TRAKT_HTTP_OK_MAX
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logger.error("Failed to revoke Trakt token", e)
            false
        }
    }
}
