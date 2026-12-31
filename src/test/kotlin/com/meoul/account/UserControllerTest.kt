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
import org.springframework.http.HttpMethod
import org.springframework.http.MediaType
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.json.JsonCompareMode
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.ResultActionsDsl
import org.springframework.test.web.servlet.request
import java.time.Instant
import java.util.concurrent.Callable
import java.util.concurrent.CyclicBarrier
import java.util.concurrent.Executors
import kotlin.test.Test

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration::class)
class UserControllerTest(
    @Autowired private val mvc: MockMvc,
    @Autowired private val tokenService: TokenService,
    @Autowired private val userService: UserService,
    @Autowired private val appUserRepository: AppUserRepository,
    @Autowired private val refreshTokenRepository: RefreshTokenRepository,
    @Autowired private val jdbcTemplate: JdbcTemplate,
) {
    private lateinit var user: AppUser
    private lateinit var accessToken: String

    @BeforeEach
    fun setUp() {
        user =
            appUserRepository.save(
                AppUser(
                    role = UserRole.USER,
                    authProvider = SocialProvider.KAKAO,
                    createdAt = Instant.now(),
                ),
            )
        accessToken = tokenService.issue(user).accessToken
    }

    @AfterEach
    fun tearDown() {
        refreshTokenRepository.deleteAll()
        appUserRepository.deleteAll()
    }

    @Test
    fun `가입 직후 내 정보는 빈 값도 null로 담아 반환한다`() {
        send(HttpMethod.GET, "/me").andExpect {
            status { isOk() }
            content {
                json(
                    """
                    {
                      "id": "${user.id}",
                      "authProvider": "kakao",
                      "pocketCapacity": 3,
                      "musicApp": null,
                      "isAdmin": false,
                      "writeBanUntil": null,
                      "nickname": null,
                      "birthYear": null,
                      "gender": null,
                      "notice": null
                    }
                    """.trimIndent(),
                    JsonCompareMode.STRICT,
                )
            }
        }
    }

    @Test
    fun `운영자이면 isAdmin이 true다`() {
        updateUser("role = 'ADMIN'")
        send(HttpMethod.GET, "/me").andExpect {
            jsonPath("$.isAdmin") { value(true) }
        }
    }

    @Test
    fun `조치 결과는 수정 응답에 담지 않고 조회할 때 한 번만 반환한다`() {
        updateUser("pending_notice = 'FALSE_REPORTED'")

        send(HttpMethod.PATCH, "/me", "{}").andExpect {
            jsonPath("$.notice") { value(null) }
        }

        send(HttpMethod.PUT, "/me/demographics", "{}").andExpect {
            status { isOk() }
            jsonPath("$.notice") { value(null) }
        }

        send(HttpMethod.GET, "/me").andExpect {
            jsonPath("$.notice") { value("falseReported") }
        }

        send(HttpMethod.GET, "/me").andExpect {
            jsonPath("$.notice") { value(null) }
        }
    }

    @Test
    fun `동시에 조회해도 조치 결과는 한 번만 반환한다`() {
        updateUser("pending_notice = 'WARNED'")

        val barrier = CyclicBarrier(2)
        val attempt =
            Callable {
                barrier.await()
                userService.getMe(user.id).notice
            }

        val notices =
            Executors.newFixedThreadPool(2).use { executor ->
                executor.invokeAll(listOf(attempt, attempt)).map { it.get() }
            }

        assertThat(notices).containsExactlyInAnyOrder(PendingNotice.WARNED, null)
    }

    @Test
    fun `쪽지 작성 정지는 끝나기 전까지만 반환한다`() {
        updateUser("write_ban_until = '2999-01-01T00:00:00Z'")

        send(HttpMethod.GET, "/me").andExpect {
            jsonPath("$.writeBanUntil") { value("2999-01-01T00:00:00Z") }
        }

        updateUser("write_ban_until = '2020-01-01T00:00:00Z'")

        send(HttpMethod.GET, "/me").andExpect {
            jsonPath("$.writeBanUntil") { value(null) }
        }
    }

    @Test
    fun `닉네임과 음악 앱 중 보낸 값만 바꾼다`() {
        send(
            HttpMethod.PATCH,
            "/me",
            """{"nickname":"가은","musicApp":"youtubeMusic"}""",
        ).andExpect {
            status { isOk() }
            jsonPath("$.nickname") { value("가은") }
            jsonPath("$.musicApp") { value("youtubeMusic") }
        }

        send(HttpMethod.PATCH, "/me", """{"musicApp":"appleMusic"}""")
        send(HttpMethod.PATCH, "/me", """{"nickname":"머울"}""")

        send(HttpMethod.GET, "/me").andExpect {
            jsonPath("$.nickname") { value("머울") }
            jsonPath("$.musicApp") { value("appleMusic") }
        }
    }

    @Test
    fun `닉네임이 규칙에 맞지 않으면 422를 반환하고 음악 앱도 바꾸지 않는다`() {
        send(
            HttpMethod.PATCH,
            "/me",
            """{"nickname":"가","musicApp":"spotify"}""",
        ).andExpect {
            status { isUnprocessableContent() }
            jsonPath("$.code") { value("nickname_invalid") }
        }

        send(HttpMethod.GET, "/me").andExpect {
            jsonPath("$.musicApp") { value(null) }
        }
    }

    @Test
    fun `출생연도와 성별을 함께 바꾸고 빠진 값은 지운다`() {
        send(
            HttpMethod.PUT,
            "/me/demographics",
            """{"birthYear":2002,"gender":"female"}""",
        ).andExpect {
            status { isOk() }
            jsonPath("$.birthYear") { value(2002) }
            jsonPath("$.gender") { value("female") }
        }

        send(HttpMethod.PUT, "/me/demographics", """{"birthYear":2002}""")
        send(HttpMethod.GET, "/me").andExpect {
            jsonPath("$.birthYear") { value(2002) }
            jsonPath("$.gender") { value(null) }
        }

        send(
            HttpMethod.PUT,
            "/me/demographics",
            """{"birthYear":null,"gender":"male"}""",
        )
        send(HttpMethod.GET, "/me").andExpect {
            jsonPath("$.birthYear") { value(null) }
            jsonPath("$.gender") { value("male") }
        }
    }

    @Test
    fun `출생연도가 범위 밖이면 422를 반환한다`() {
        send(
            HttpMethod.PUT,
            "/me/demographics",
            """{"birthYear":1800,"gender":"male"}""",
        ).andExpect {
            status { isUnprocessableContent() }
            jsonPath("$.code") { value("birth_year_invalid") }
        }
    }

    @Test
    fun `정해지지 않은 성별과 음악 앱은 400을 반환한다`() {
        listOf(""""other"""", "0").forEach { gender ->
            send(
                HttpMethod.PUT,
                "/me/demographics",
                """{"birthYear":2002,"gender":$gender}""",
            ).andExpect {
                status { isBadRequest() }
                jsonPath("$.code") { value("bad_request") }
            }
        }

        send(HttpMethod.PATCH, "/me", """{"musicApp":"melon"}""").andExpect {
            status { isBadRequest() }
        }
    }

    @Test
    fun `토큰이 없거나 탈퇴한 회원이면 401을 반환한다`() {
        mvc.request(HttpMethod.GET, "/me").andExpect {
            status { isUnauthorized() }
        }

        updateUser("withdrawn_at = now()")

        send(HttpMethod.GET, "/me").andExpect {
            status { isUnauthorized() }
            jsonPath("$.code") { value("unauthorized") }
        }
    }

    private fun updateUser(assignment: String) {
        jdbcTemplate.update(
            "update app_user set $assignment where id = ?",
            user.id,
        )
    }

    private fun send(
        method: HttpMethod,
        path: String,
        body: String? = null,
    ): ResultActionsDsl =
        mvc.request(method, path) {
            header(HttpHeaders.AUTHORIZATION, "Bearer $accessToken")
            body?.let {
                contentType = MediaType.APPLICATION_JSON
                content = it
            }
        }
}
