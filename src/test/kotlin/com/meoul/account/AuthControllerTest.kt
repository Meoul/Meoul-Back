package com.meoul.account
import com.meoul.TestcontainersConfiguration
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.context.annotation.Import
import org.springframework.http.HttpHeaders
import org.springframework.http.MediaType
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.ResultActionsDsl
import org.springframework.test.web.servlet.post
import java.time.Instant
import kotlin.test.Test

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration::class)
class AuthControllerTest(
    @Autowired private val mvc: MockMvc,
    @Autowired private val tokenService: TokenService,
    @Autowired private val appUserRepository: AppUserRepository,
    @Autowired private val refreshTokenRepository: RefreshTokenRepository,
) {
    private lateinit var tokens: TokenResponse

    @BeforeEach
    fun setUp() {
        val user =
            appUserRepository.save(
                AppUser(
                    role = UserRole.USER,
                    authProvider = SocialProvider.KAKAO,
                    createdAt = Instant.now(),
                ),
            )
        tokens = tokenService.issue(user)
    }

    @AfterEach
    fun tearDown() {
        refreshTokenRepository.deleteAll()
        appUserRepository.deleteAll()
    }

    @Test
    fun `액세스 토큰 없이 갱신하면 새 토큰 두 개를 반환한다`() {
        post("/auth/refresh", body(tokens.refreshToken)).andExpect {
            status { isOk() }
            jsonPath("$.accessToken") { isNotEmpty() }
            jsonPath("$.refreshToken") { isNotEmpty() }
        }
    }

    @Test
    fun `모르는 토큰으로 갱신하면 401을 반환한다`() {
        post("/auth/refresh", body("unknown")).andExpect {
            status { isUnauthorized() }
            jsonPath("$.code") { value("unauthorized") }
        }
    }

    @Test
    fun `토큰이 비었거나 빠진 요청은 400을 반환한다`() {
        listOf(body(" "), "{}", """{"refreshToken":null}""").forEach { content ->
            post("/auth/refresh", content).andExpect {
                status { isBadRequest() }
                jsonPath("$.code") { value("bad_request") }
            }
        }
    }

    @Test
    fun `로그아웃하면 204를 반환하고 그 토큰으로 갱신할 수 없다`() {
        post(
            "/auth/logout",
            body(tokens.refreshToken),
            tokens.accessToken,
        ).andExpect {
            status { isNoContent() }
        }
        post("/auth/refresh", body(tokens.refreshToken)).andExpect {
            status {
                isUnauthorized()
            }
        }
    }

    @Test
    fun `액세스 토큰 없이 로그아웃하면 401을 반환한다`() {
        post("/auth/logout", body(tokens.refreshToken)).andExpect {
            status {
                isUnauthorized()
            }
        }
        assertThat(refreshTokenRepository.findAll()).noneMatch {
            it.isRevoked()
        }
    }

    private fun body(refreshToken: String): String =
        """
{"refreshToken":"$refreshToken"}"""

    private fun post(
        path: String,
        body: String,
        accessToken: String? = null,
    ): ResultActionsDsl =
        mvc.post(path) {
            contentType = MediaType.APPLICATION_JSON
            content = body
            accessToken?.let { header(HttpHeaders.AUTHORIZATION, "Bearer $it") }
        }
}
