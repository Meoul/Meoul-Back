package com.meoul.account

import org.springframework.boot.context.properties.ConfigurationProperties

@ConfigurationProperties("meoul.auth")
data class SocialAuthProperties(
    val kakao: Kakao,
    val google: Google,
    val apple: Apple,
) {
    data class Kakao(
        val appId: Long,
    )

    data class Google(
        val clientIds: List<String>,
    ) {
        init {
            require(clientIds.isNotEmpty()) { "meoul.auth.google.client-ids must not be empty" }
        }
    }

    data class Apple(
        val audiences: List<String>,
    ) {
        init {
            require(audiences.isNotEmpty()) { "meoul.auth.apple.audiences must not be empty" }
        }
    }
}
