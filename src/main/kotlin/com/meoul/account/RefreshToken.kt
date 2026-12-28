package com.meoul.account

import jakarta.persistence.Entity
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import java.time.Duration
import java.time.Instant

@Entity
class RefreshToken(
    val userId: Long,
    val tokenHash: String,
    val expiresAt: Instant,
    val createdAt: Instant,
) {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long = 0

    var revokedAt: Instant? = null
        protected set

    fun isRevoked(): Boolean = revokedAt != null

    fun isExpiredAt(now: Instant): Boolean = now >= expiresAt

    fun revoke(now: Instant) {
        if (revokedAt == null) {
            revokedAt = now
        }
    }

    companion object {
        private val TTL = Duration.ofDays(60)

        fun issue(
            userId: Long,
            tokenHash: String,
            now: Instant,
        ): RefreshToken =
            RefreshToken(
                userId = userId,
                tokenHash = tokenHash,
                expiresAt = now.plus(TTL),
                createdAt = now,
            )
    }
}
