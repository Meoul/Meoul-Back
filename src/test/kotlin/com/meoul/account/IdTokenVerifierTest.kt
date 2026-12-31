package com.meoul.account

import com.meoul.global.error.DomainException
import com.nimbusds.jose.JWSAlgorithm
import com.nimbusds.jose.JWSHeader
import com.nimbusds.jose.crypto.RSASSASigner
import com.nimbusds.jose.jwk.JWKSet
import com.nimbusds.jose.jwk.RSAKey
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator
import com.nimbusds.jose.jwk.source.ImmutableJWKSet
import com.nimbusds.jwt.JWTClaimsSet
import com.nimbusds.jwt.SignedJWT
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import java.time.Duration
import java.time.Instant
import java.util.Date
import kotlin.test.Test

class IdTokenVerifierTest {
    private val key = RSAKeyGenerator(2048).keyID("test").generate()
    private val verifier =
        IdTokenVerifier(
            jwkSource = ImmutableJWKSet(JWKSet(key.toPublicJWK())),
            issuers =
                setOf(
                    "https://accounts.google.com",
                    "accounts.google.com",
                ),
            audiences = listOf("our-web", "our-ios"),
        )

    @Test
    fun `서명과 발급자, 대상이 맞으면 사용자 고유값을 반환한다`() {
        assertThat(verifier.verify(idToken())).isEqualTo("google-sub")
        assertThat(
            verifier.verify(
                idToken(
                    issuer = "accounts.google.com",
                    audience =
                        "our-ios",
                ),
            ),
        ).isEqualTo("google-sub")
    }

    @Test
    fun `다른 앱이 받은 토큰은 거절한다`() {
        assertRejected(idToken(audience = "other-app"))
        assertRejected(idToken(audience = null))
    }

    @Test
    fun `다른 발급자의 토큰은 거절한다`() {
        assertRejected(idToken(issuer = "https://evil.example.com"))
    }

    @Test
    fun `만료됐거나 만료 시각이 없는 토큰은 거절한다`() {
        assertRejected(
            idToken(
                expiresAt =
                    Instant.now().minus(Duration.ofMinutes(5)),
            ),
        )
        assertRejected(idToken(expiresAt = null))
    }

    @Test
    fun `다른 키로 서명한 토큰은 거절한다`() {
        assertRejected(
            idToken(
                signingKey =
                    RSAKeyGenerator(2048).keyID("test").generate(),
            ),
        )
    }

    @Test
    fun `토큰 모양이 아니거나 고유값이 없으면 거절한다`() {
        assertRejected("")
        assertRejected("not-a-token")
        assertRejected(idToken(subject = null))
    }

    private fun assertRejected(idToken: String) {
        assertThatThrownBy {
            verifier.verify(idToken)
        }.isInstanceOf(DomainException.SocialInvalid::class.java)
    }

    private fun idToken(
        issuer: String = "https://accounts.google.com",
        audience: String? = "our-web",
        subject: String? = "google-sub",
        expiresAt: Instant? = Instant.now().plus(Duration.ofMinutes(5)),
        signingKey: RSAKey = key,
    ): String {
        val claims =
            JWTClaimsSet
                .Builder()
                .issuer(issuer)
                .audience(audience)
                .subject(subject)
                .expirationTime(expiresAt?.let(Date::from))
                .build()
        val header =
            JWSHeader.Builder(JWSAlgorithm.RS256).keyID(signingKey.keyID).build()
        return SignedJWT(header, claims)
            .apply {
                sign(RSASSASigner(signingKey))
            }.serialize()
    }
}
