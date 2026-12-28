package com.meoul.global.security
import com.meoul.TestcontainersConfiguration
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.context.annotation.Import
import org.springframework.http.HttpHeaders
import org.springframework.test.web.servlet.MockHttpServletRequestDsl
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.get
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RestController
import java.time.Duration
import java.time.Instant
import kotlin.test.Test

@SpringBootTest
@AutoConfigureMockMvc
@Import(
    TestcontainersConfiguration::class,
    SecurityConfigTest.TestController::class,
)
class SecurityConfigTest(
    @Autowired private val mvc: MockMvc,
    @Autowired private val accessTokenIssuer: AccessTokenIssuer,
) {
    @Test
    fun `토큰이 없으면 공통 오류 형식으로 401을 반환한다`() {
        mvc.get("/test/me").andExpect {
            status { isUnauthorized() }
            jsonPath("$.code") { value("unauthorized") }
            jsonPath("$.message") { value("로그인이 필요해요") }
        }
    }

    @Test
    fun `만료된 토큰이면 401을 반환한다`() {
        mvc.get("/test/me") { bearer(expiredToken()) }.andExpect {
            status { isUnauthorized() }
            jsonPath("$.code") { value("unauthorized") }
        }
    }

    @Test
    fun `유효한 토큰이면 컨트롤러가 사용자 ID를 받는다`() {
        mvc.get("/test/me") { bearer(token("USER")) }.andExpect {
            status { isOk() }
            content { string("7") }
        }
    }

    @Test
    fun `일반 사용자가 운영자 경로를 부르면 공통 오류 형식으로 403을 반환한다`() {
        mvc.get("/admin/test") { bearer(token("USER")) }.andExpect {
            status { isForbidden() }
            jsonPath("$.code") { value("forbidden") }
            jsonPath("$.message") { value("접근 권한이 없어요") }
        }
    }

    @Test
    fun `운영자는 운영자 경로를 부를 수 있다`() {
        mvc.get("/admin/test") { bearer(token("ADMIN")) }.andExpect { status { isOk() } }
    }

    @Test
    fun `공개 경로는 토큰이 없거나 만료돼도 열린다`() {
        mvc.get("/app/status").andExpect { status { isOk() } }
        mvc.get("/app/status") { bearer(expiredToken()) }.andExpect { status { isOk() } }
        mvc.get("/actuator/health").andExpect { status { isOk() } }
    }

    private fun token(role: String): String =
        accessTokenIssuer.issue(
            userId =
            7,
            role = role,
            now = Instant.now(),
        )

    private fun expiredToken(): String =
        accessTokenIssuer.issue(
            userId = 7,
            role = "USER",
            now =
                Instant.now().minus(Duration.ofMinutes(32)),
        )

    private fun MockHttpServletRequestDsl.bearer(token: String) {
        header(HttpHeaders.AUTHORIZATION, "Bearer $token")
    }

    @RestController
    class TestController {
        @GetMapping("/test/me")
        fun me(
            @CurrentUserId userId: Long,
        ): String = userId.toString()

        @GetMapping("/admin/test")
        fun admin(): String = "ok"

        @GetMapping("/app/status")
        fun status(): String = "ok"
    }
}
