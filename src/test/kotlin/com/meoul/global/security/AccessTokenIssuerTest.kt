package com.meoul.global.security
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.springframework.security.oauth2.jwt.JwtException
import java.time.Duration
import java.time.Instant
import kotlin.test.Test

class AccessTokenIssuerTest {
    private val config = JwtConfig()
    private val properties = JwtProperties("unit-test-jwt-secret0123456789abcdef")
    private val issuer = AccessTokenIssuer(config.jwtEncoder(properties))
    private val decoder = config.jwtDecoder(properties)

    @Test
    fun `발급한 토큰에서 사용자 ID와 역할을 읽고 30분 뒤에 만료된다`() {
        val jwt =
            decoder.decode(
                issuer.issue(
                    userId = 7,
                    role = "USER",
                    now =
                        Instant.now(),
                ),
            )
        assertThat(jwt.subject).isEqualTo("7")
        assertThat(jwt.getClaimAsString("role")).isEqualTo("USER")
        assertThat(
            Duration.between(
                jwt.issuedAt,
                jwt.expiresAt,
            ),
        ).isEqualTo(Duration.ofMinutes(30))
    }

    @Test
    fun `만료된 토큰은 거절한다`() {
// 검증기가 시계 오차 60초를 봐주므로 만료 뒤 2분이 지난 토큰을 쓴다.
        val token =
            issuer.issue(
                userId = 7,
                role = "USER",
                now =
                    Instant.now().minus(Duration.ofMinutes(32)),
            )
        assertThatThrownBy {
            decoder.decode(token)
        }.isInstanceOf(JwtException::class.java)
    }

    @Test
    fun `다른 키로 서명한 토큰은 거절한다`() {
        val otherProperties = JwtProperties("other-unit-test-secret0123456789abcdef")
        val otherIssuer =
            AccessTokenIssuer(config.jwtEncoder(otherProperties))
        val token =
            otherIssuer.issue(
                userId = 7,
                role = "ADMIN",
                now =
                    Instant.now(),
            )
        assertThatThrownBy {
            decoder.decode(token)
        }.isInstanceOf(JwtException::class.java)
    }

    @Test
    fun `32바이트보다 짧은 키는 거절한다`() {
        assertThatThrownBy {
            JwtProperties("short")
        }.isInstanceOf(IllegalArgumentException::class.java)
    }
}
