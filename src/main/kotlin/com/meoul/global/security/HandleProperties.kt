package com.meoul.global.security

import org.springframework.boot.context.properties.ConfigurationProperties

@ConfigurationProperties("meoul.handle")
class HandleProperties(
    val secret: String,
) {
    init {
        require(secret.toByteArray().size >= 32) {
            "meoul.handle.secret must be at least 32 bytes"
        }
    }
}
