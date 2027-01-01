package com.meoul.global.config

import io.swagger.v3.oas.models.Components
import io.swagger.v3.oas.models.OpenAPI
import io.swagger.v3.oas.models.info.Info
import io.swagger.v3.oas.models.security.SecurityRequirement
import io.swagger.v3.oas.models.security.SecurityScheme
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

@Configuration(proxyBeanMethods = false)
class OpenApiConfig {
    @Bean
    fun openApi(): OpenAPI =
        OpenAPI()
            .info(Info().title("머울 API").version("v1"))
            .components(Components().addSecuritySchemes(BEARER_AUTH, bearerScheme()))
            .addSecurityItem(SecurityRequirement().addList(BEARER_AUTH))

    private fun bearerScheme(): SecurityScheme =
        SecurityScheme()
            .type(SecurityScheme.Type.HTTP)
            .scheme("bearer")
            .bearerFormat("JWT")

    companion object {
        private const val BEARER_AUTH = "bearerAuth"
    }
}
