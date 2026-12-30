package com.meoul.account

import com.meoul.global.config.ExternalHttpProperties
import com.nimbusds.jose.jwk.source.JWKSource
import com.nimbusds.jose.jwk.source.JWKSourceBuilder
import com.nimbusds.jose.proc.SecurityContext
import com.nimbusds.jose.util.DefaultResourceRetriever
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import java.net.URI
import java.time.Duration

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(SocialAuthProperties::class)
class SocialAuthConfig {
    @Bean
    fun googleIdTokenVerifier(
        properties: SocialAuthProperties,
        http: ExternalHttpProperties,
    ): IdTokenVerifier =
        IdTokenVerifier(
            jwkSource =
                jwkSource(
                    url =
                        "https://www.googleapis.com/oauth2/v3/certs",
                    http = http,
                ),
            issuers =
                setOf(
                    "https://accounts.google.com",
                    "accounts.google.com",
                ),
            audiences = properties.google.clientIds,
        )

    @Bean
    fun appleIdTokenVerifier(
        properties: SocialAuthProperties,
        http: ExternalHttpProperties,
    ): IdTokenVerifier =
        IdTokenVerifier(
            jwkSource =
                jwkSource(
                    url =
                        "https://appleid.apple.com/auth/keys",
                    http = http,
                ),
            issuers = setOf("https://appleid.apple.com"),
            audiences = properties.apple.audiences,
        )

    private fun jwkSource(
        url: String,
        http: ExternalHttpProperties,
    ): JWKSource<SecurityContext> {
        val connectTimeout = http.connectTimeout.toMillis().toInt()
        val readTimeout = http.readTimeout.toMillis().toInt()
        return JWKSourceBuilder
            .create<SecurityContext>(
                URI(url).toURL(),
                DefaultResourceRetriever(
                    connectTimeout,
                    readTimeout,
                    MAX_JWKS_BYTES,
                ),
            ).cache(
                Duration.ofDays(1).toMillis(),
                Duration.ofSeconds(15).toMillis(),
            ).build()
    }

    companion object {
        private const val MAX_JWKS_BYTES = 50 * 1024
    }
}
