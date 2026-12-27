package com.meoul.account

import jakarta.persistence.Entity
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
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
}
