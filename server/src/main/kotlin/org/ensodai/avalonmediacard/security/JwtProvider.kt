package org.ensodai.avalonmediacard.security

import com.auth0.jwt.JWT
import com.auth0.jwt.algorithms.Algorithm
import com.auth0.jwt.exceptions.JWTVerificationException
import java.util.Date
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.uuid.Uuid
import org.ensodai.avalonmediacard.contract.model.UserRole
import org.slf4j.LoggerFactory

object JwtProvider {
    private val logger = LoggerFactory.getLogger(JwtProvider::class.java)
    private val jwtSecret: String by lazy {
        System.getenv("JWT_SECRET")?.takeIf { it.isNotBlank() } ?: "SUPER_SECRET_KEY_AVALON"
    }
    private const val ISSUER = "avalon"
    private val TOKEN_TTL = 30.days
    private val algorithm by lazy { Algorithm.HMAC256(jwtSecret) }

    fun generateToken(
        userId: Uuid,
        username: String,
        role: UserRole,
        clock: Clock = Clock.System
    ): String {
        val expiresAt = Date((clock.now() + TOKEN_TTL).toEpochMilliseconds())
        return JWT.create()
            .withIssuer(ISSUER)
            .withClaim("userId", userId.toString())
            .withClaim("username", username)
            .withClaim("role", role.name)
            .withExpiresAt(expiresAt)
            .sign(algorithm)
    }

    fun verifyToken(token: String): DecodedJwtPayload? {
        return try {
            val verifier = JWT.require(algorithm).withIssuer(ISSUER).build()
            val decoded = verifier.verify(token)
            val userIdStr = decoded.getClaim("userId").asString()
            val username = decoded.getClaim("username").asString()
            if (userIdStr == null || username == null) {
                null
            } else {
                val roleStr = decoded.getClaim("role").asString() ?: "USER"
                val role = enumValues<UserRole>().firstOrNull { it.name == roleStr } ?: UserRole.USER
                DecodedJwtPayload(userId = Uuid.parse(userIdStr), username = username, role = role)
            }
        } catch (e: JWTVerificationException) {
            logger.debug("JWT verification failed: {}", e.message)
            null
        } catch (e: IllegalArgumentException) {
            logger.debug("JWT payload invalid: {}", e.message)
            null
        }
    }
}

data class DecodedJwtPayload(
    val userId: Uuid,
    val username: String,
    val role: UserRole
)
