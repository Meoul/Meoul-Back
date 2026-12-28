package com.meoul

import org.springframework.boot.test.context.TestConfiguration
import org.springframework.boot.testcontainers.service.connection.ServiceConnection
import org.springframework.context.annotation.Bean
import org.springframework.test.context.DynamicPropertyRegistrar
import org.testcontainers.postgresql.PostgreSQLContainer
import org.testcontainers.utility.DockerImageName

@TestConfiguration(proxyBeanMethods = false)
class TestcontainersConfiguration {
    @Bean
    @ServiceConnection
    fun postgres(): PostgreSQLContainer =
        PostgreSQLContainer(
            DockerImageName
                .parse("postgis/postgis:17-3.5-alpine")
                .asCompatibleSubstituteFor("postgres"),
        )

    // CI에는 application-local.yml이 없어 테스트 전용 키를 넣는다.
    @Bean
    fun testJwtSecret(): DynamicPropertyRegistrar =
        DynamicPropertyRegistrar { registry ->
            registry.add("meoul.jwt.secret") { "test-only-jwt-secret-0123456789abcdef" }
        }
}
