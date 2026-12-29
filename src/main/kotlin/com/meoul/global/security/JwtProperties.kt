package com.meoul.global.security
import org.springframework.boot.context.properties.ConfigurationProperties

@ConfigurationProperties("meoul.jwt")
class JwtProperties(
    val secret: String,
) {
    init {
        require(secret.toByteArray().size >= 32) {
            "meoul.jwt.secret must be at least 32 bytes"
        }
    }
}
