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
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.post
import java.time.Instant
import java.util.concurrent.Callable
import java.util.concurrent.CyclicBarrier
import java.util.concurrent.Executors
import kotlin.test.Test

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration::class)
class ConsentControllerTest(
    @Autowired private val mvc: MockMvc,
    @Autowired private val tokenService: TokenService,
    @Autowired private val consentService: ConsentService,
    @Autowired private val appUserRepository: AppUserRepository,
    @Autowired private val refreshTokenRepository: RefreshTokenRepository,
    @Autowired private val consentRepository: ConsentRepository,
) {
    private lateinit var user: AppUser
    private lateinit var accessToken: String

    @BeforeEach
    fun setUp() {
        user = saveUser()
        accessToken = tokenService.issue(user).accessToken
    }

    @AfterEach
    fun tearDown() {
        consentRepository.deleteAll()
        refreshTokenRepository.deleteAll()
        appUserRepository.deleteAll()
    }

    @Test
    fun `동의한 적이 없으면 JSON null을 반환한다`() {
        val otherUser = saveUser()
        consentService.agree(
            userId = otherUser.id,
            version =
                Consent.CURRENT_VERSION,
        )
        latest().andExpect {
            status { isOk() }
            content { string("null") }
        }
    }

    @Test
    fun `약관에 동의하면 저장하고 마지막 동의로 조회된다`() {
        agree("""{"version":${Consent.CURRENT_VERSION}}""").andExpect {
            status { isOk() }
            jsonPath("$.version") { value(Consent.CURRENT_VERSION) }
            jsonPath("$.agreedAt") { isNotEmpty() }
        }
        latest().andExpect {
            status { isOk() }
            jsonPath("$.version") { value(Consent.CURRENT_VERSION) }
            jsonPath("$.agreedAt") { isNotEmpty() }
        }
    }

    @Test
    fun `처음 동의한 응답과 다시 조회한 응답의 동의 시각이 같다`() {
        val first = consentService.agree(userId = user.id, version = Consent.CURRENT_VERSION)
        val latest = consentService.latest(user.id)

        assertThat(latest?.agreedAt).isEqualTo(first.agreedAt)
    }

    @Test
    fun `여러 번 동의했으면 가장 높은 버전을 반환한다`() {
        listOf(1, 3, 2).forEach { version ->
            consentRepository.save(
                Consent(
                    userId = user.id,
                    version =
                    version,
                    agreedAt = Instant.now(),
                ),
            )
        }
        latest().andExpect { jsonPath("$.version") { value(3) } }
    }

    @Test
    fun `옛 버전이면 422를 반환하고 저장하지 않는다`() {
        agree("""{"version":${Consent.CURRENT_VERSION - 1}}""").andExpect {
            status { isUnprocessableContent() }
            jsonPath("$.code") { value("consent_outdated") }
        }
        assertThat(consentRepository.findAll()).isEmpty()
    }

    @Test
    fun `버전이 빠진 요청은 400을 반환한다`() {
        listOf("{}", """{"version":null}""").forEach { body ->
            agree(body).andExpect {
                status { isBadRequest() }
                jsonPath("$.code") { value("bad_request") }
            }
        }
    }

    @Test
    fun `같은 버전에 동시에 동의해도 한 번만 저장한다`() {
        val barrier = CyclicBarrier(2)
        val attempt =
            Callable {
                barrier.await()
                consentService.agree(
                    userId = user.id,
                    version =
                        Consent.CURRENT_VERSION,
                )
            }
        Executors.newFixedThreadPool(2).use { executor ->
            executor.invokeAll(listOf(attempt, attempt)).forEach { it.get() }
        }
        assertThat(consentRepository.findAll()).hasSize(1)
    }

    @Test
    fun `토큰이 없으면 401을 반환한다`() {
        mvc.get("/consents/latest").andExpect { status { isUnauthorized() } }
        mvc.post("/consents").andExpect { status { isUnauthorized() } }
    }

    private fun saveUser(): AppUser =
        appUserRepository.save(
            AppUser(
                role = UserRole.USER,
                authProvider = SocialProvider.KAKAO,
                createdAt = Instant.now(),
            ),
        )

    private fun agree(body: String): ResultActionsDsl =
        mvc.post("/consents") {
            header(HttpHeaders.AUTHORIZATION, "Bearer $accessToken")
            contentType = MediaType.APPLICATION_JSON
            content = body
        }

    private fun latest(): ResultActionsDsl =
        mvc.get("/consents/latest") {
            header(HttpHeaders.AUTHORIZATION, "Bearer $accessToken")
        }
}
