package com.meoul.global.config

import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.http.client.JdkClientHttpRequestFactory
import org.springframework.web.client.RestClient
import java.net.http.HttpClient

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(ExternalHttpProperties::class)
class ExternalHttpClientConfig {
    @Bean
    fun externalRestClient(properties: ExternalHttpProperties): RestClient {
        val httpClient =
            HttpClient
                .newBuilder()
                .connectTimeout(properties.connectTimeout)
                .build()
        val factory =
            JdkClientHttpRequestFactory(httpClient).apply {
                setReadTimeout(properties.readTimeout)
            }

        return RestClient.builder().requestFactory(factory).build()
    }
}
