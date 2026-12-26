package com.meoul.global.config

import org.springframework.boot.context.properties.ConfigurationProperties
import java.time.Duration

@ConfigurationProperties("meoul.external.http")
data class ExternalHttpProperties(
    val connectTimeout: Duration = Duration.ofSeconds(3),
    val readTimeout: Duration = Duration.ofSeconds(5),
) {
    init {
        require(connectTimeout.toMillis() in 1..Int.MAX_VALUE.toLong()) { "Invalid connect timeout" }
        require(readTimeout.toMillis() in 1..Int.MAX_VALUE.toLong()) { "Invalid read timeout" }
    }
}
