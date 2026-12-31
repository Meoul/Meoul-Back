package com.meoul.global.config

import org.springframework.boot.context.properties.ConfigurationProperties

@ConfigurationProperties("meoul.api")
data class ApiProperties(
    val baseUrl: String = "",
)
