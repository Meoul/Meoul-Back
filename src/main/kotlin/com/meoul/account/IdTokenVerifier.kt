package com.meoul.account

import com.meoul.global.error.DomainException
import com.nimbusds.jose.jwk.source.JWKSource
import com.nimbusds.jose.proc.SecurityContext
import org.slf4j.LoggerFactory
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator
import org.springframework.security.oauth2.jwt.JwtClaimNames
import org.springframework.security.oauth2.jwt.JwtClaimValidator
import org.springframework.security.oauth2.jwt.JwtException
import org.springframework.security.oauth2.jwt.JwtTimestampValidator
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder

class IdTokenVerifier(
    jwkSource: JWKSource<SecurityContext>,
    issuers: Set<String>,
    audiences: Collection<String>,
) {
    private val log = LoggerFactory.getLogger(javaClass)
    private val decoder =
        NimbusJwtDecoder.withJwkSource(jwkSource).build().apply {
            setJwtValidator(
                DelegatingOAuth2TokenValidator(
                    JwtTimestampValidator().apply { setAllowEmptyExpiryClaim(false) },
                    JwtClaimValidator<String>(JwtClaimNames.ISS) { it in issuers },
                    JwtClaimValidator<Collection<String>>(JwtClaimNames.AUD) { aud ->
                        aud != null && aud.any { it in audiences }
                    },
                ),
            )
        }

    fun verify(idToken: String): String =
        try {
            decoder.decode(idToken).subject ?: throw DomainException.SocialInvalid()
        } catch (e: JwtException) {
            log.warn("ID token rejected: {}", e.javaClass.simpleName)
            throw DomainException.SocialInvalid()
        }
}
