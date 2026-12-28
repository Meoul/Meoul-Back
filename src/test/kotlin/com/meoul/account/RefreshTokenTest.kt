package com.meoul.account

import org.assertj.core.api.Assertions.assertThat
import java.time.Duration
import java.time.Instant
import kotlin.test.Test

class RefreshTokenTest {
    private val now = Instant.parse("2026-12-28T00:00:00Z")
    private val token = RefreshToken.issue(userId = 1, tokenHash = "hash", now = now)

    @Test
    fun `발급하고 60일이 되는 순간 만료된다`() {
        val expiresAt = now.plus(Duration.ofDays(60))
        assertThat(token.isExpiredAt(expiresAt.minusSeconds(1))).isFalse()
        assertThat(token.isExpiredAt(expiresAt)).isTrue()
    }

    @Test
    fun `다시 폐기해도 처음 폐기한 시각을 유지한다`() {
        token.revoke(now)
        token.revoke(now.plusSeconds(10))
        assertThat(token.isRevoked()).isTrue()
        assertThat(token.revokedAt).isEqualTo(now)
    }
}
