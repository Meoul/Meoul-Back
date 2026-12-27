package com.meoul.global.config

import com.sun.net.httpserver.HttpServer
import org.junit.jupiter.api.Test
import org.springframework.boot.test.context.runner.ApplicationContextRunner
import org.springframework.web.client.HttpClientErrorException
import org.springframework.web.client.ResourceAccessException
import org.springframework.web.client.RestClient
import java.net.InetSocketAddress
import java.net.http.HttpTimeoutException
import java.time.Duration
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs

class ExternalHttpClientConfigTest {
    @Test
    fun `POST 인증 실패 시 401 응답 본문을 유지한다`() {
        withServer { client, url ->
            val error =
                assertFailsWith<HttpClientErrorException.Unauthorized> {
                    client
                        .post()
                        .uri(url)
                        .body("test")
                        .retrieve()
                        .toBodilessEntity()
                }
            assertEquals("unauthorized", error.responseBodyAsString)
        }
    }

    @Test
    fun `PATCH 요청을 서버에 전송한다`() {
        withServer { client, url ->
            val result =
                client
                    .patch()
                    .uri(url)
                    .body("test")
                    .retrieve()
                    .body(String::class.java)
            assertEquals("PATCH", result)
        }
    }

    private fun withServer(test: (RestClient, String) -> Unit) {
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/") { exchange ->
            exchange.use {
                it.requestBody.readAllBytes()
                val post = it.requestMethod == "POST"
                val body = (if (post) "unauthorized" else it.requestMethod).toByteArray()
                it.responseHeaders.set("Content-Type", "text/plain")
                it.sendResponseHeaders(if (post) 401 else 200, body.size.toLong())
                it.responseBody.write(body)
            }
        }
        server.start()
        try {
            runner.run { context ->
                test(context.getBean(RestClient::class.java), "http://127.0.0.1:${server.address.port}/")
            }
        } finally {
            server.stop(0)
        }
    }

    private val runner = ApplicationContextRunner().withUserConfiguration(ExternalHttpClientConfig::class.java)

    @Test
    fun `설정이 없으면 연결 2초와 읽기 5초를 사용한다`() {
        runner.run { context ->
            val properties = context.getBean(ExternalHttpProperties::class.java)
            assertEquals(Duration.ofSeconds(2), properties.connectTimeout)
            assertEquals(Duration.ofSeconds(5), properties.readTimeout)
        }
    }

    @Test
    fun `외부 설정을 반영하고 응답이 늦으면 읽기 타임아웃이 발생한다`() {
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/slow") { exchange ->
            exchange.use { Thread.sleep(600) }
        }
        server.start()
        try {
            runner
                .withPropertyValues("meoul.external.http.connect-timeout=1s", "meoul.external.http.read-timeout=100ms")
                .run { context ->
                    val properties = context.getBean(ExternalHttpProperties::class.java)
                    assertEquals(Duration.ofSeconds(1), properties.connectTimeout)
                    assertEquals(Duration.ofMillis(100), properties.readTimeout)
                    val client = context.getBean(RestClient::class.java)
                    val failure =
                        assertFailsWith<ResourceAccessException> {
                            client
                                .get()
                                .uri("http://127.0.0.1:${server.address.port}/slow")
                                .retrieve()
                                .toBodilessEntity()
                        }
                    assertIs<HttpTimeoutException>(failure.cause)
                }
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun `무제한 대기가 되는 0밀리초 설정은 거부한다`() {
        assertFailsWith<IllegalArgumentException> { ExternalHttpProperties(connectTimeout = Duration.ZERO) }
        assertFailsWith<IllegalArgumentException> { ExternalHttpProperties(readTimeout = Duration.ZERO) }
    }
}
