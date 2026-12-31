package com.meoul.account

import com.meoul.TestcontainersConfiguration
import com.meoul.global.error.DomainException
import com.meoul.global.security.HmacHasher
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.mockito.BDDMockito.given
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.context.annotation.Import
import org.springframework.http.MediaType
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.ResultActionsDsl
import org.springframework.test.web.servlet.post
import java.time.Duration
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.UUID
import java.util.concurrent.Callable
import java.util.concurrent.CyclicBarrier
import java.util.concurrent.Executors
import kotlin.test.Test

// 카카오만 가짜로 바꾸고, Google과 Apple은 idToken이 없을 때의 실제 동작을 본다.
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration::class)
class SocialSignInControllerTest(
    @Autowired private val mvc: MockMvc,
    @Autowired private val accountService: AccountService,
    @Autowired private val appUserRepository: AppUserRepository,
    @Autowired private val socialAccountRepository: SocialAccountRepository,
    @Autowired private val suspendedIdentityRepository: SuspendedIdentityRepository,
    @Autowired private val consentRepository: ConsentRepository,
    @Autowired private val refreshTokenRepository: RefreshTokenRepository,
    @Autowired private val hmacHasher: HmacHasher,
) {
    @MockitoBean
    private lateinit var kakaoTokenVerifier: KakaoTokenVerifier

    // 요청 수 제한이 테스트끼리 섞이지 않게 테스트마다 다른 주소를 쓴다.
    private val clientIp = UUID.randomUUID().toString()

    @BeforeEach
    fun setUp() {
        given(kakaoTokenVerifier.verify("good")).willReturn(SUBJECT)
        given(kakaoTokenVerifier.verify("bad")).willThrow(DomainException.SocialInvalid())
    }

    @AfterEach
    fun tearDown() {
        consentRepository.deleteAll()
        refreshTokenRepository.deleteAll()
        socialAccountRepository.deleteAll()
        suspendedIdentityRepository.deleteAll()
        appUserRepository.deleteAll()
    }

    @Test
    fun `처음 온 사용자가 동의하면 계정과 동의를 저장하고 토큰을 준다`() {
        signIn(kakao(consentVersion = Consent.CURRENT_VERSION)).andExpect {
            status { isOk() }
            jsonPath("$.accessToken") { isNotEmpty() }
            jsonPath("$.refreshToken") { isNotEmpty() }
            jsonPath("$.created") { value(true) }
            jsonPath("$.user.authProvider") { value("kakao") }
            jsonPath("$.user.pocketCapacity") { value(3) }
        }

        val user = appUserRepository.findAll().single()
        assertThat(user.role).isEqualTo(UserRole.USER)
        assertThat(socialAccountRepository.findAll().single().userId).isEqualTo(user.id)
        assertThat(consentRepository.findAll().single().version).isEqualTo(Consent.CURRENT_VERSION)
    }

    @Test
    fun `처음 온 사용자가 동의하지 않았으면 422를 반환하고 아무것도 만들지 않는다`() {
        signIn(kakao(consentVersion = null)).andExpect {
            status { isUnprocessableContent() }
            jsonPath("$.code") { value("consent_required") }
        }

        assertNothingSaved()
    }

    @Test
    fun `옛 약관에 동의했으면 422를 반환하고 계정도 만들지 않는다`() {
        signIn(kakao(consentVersion = Consent.CURRENT_VERSION - 1)).andExpect {
            status { isUnprocessableContent() }
            jsonPath("$.code") { value("consent_outdated") }
        }

        assertNothingSaved()
    }

    @Test
    fun `이미 가입한 사용자는 동의 없이 같은 계정으로 로그인한다`() {
        val first = signInDirectly()

        signIn(kakao(consentVersion = null)).andExpect {
            status { isOk() }
            jsonPath("$.created") { value(false) }
            jsonPath("$.user.id") { value(first.user.id) }
        }

        assertThat(appUserRepository.findAll()).hasSize(1)
        assertThat(consentRepository.findAll()).hasSize(1)
    }

    @Test
    fun `소셜 서비스가 다르면 고유값이 같아도 다른 계정이다`() {
        val kakao = signInDirectly()
        val google = signInDirectly(provider = SocialProvider.GOOGLE)

        assertThat(google.created).isTrue()
        assertThat(google.user.id).isNotEqualTo(kakao.user.id)
    }

    @Test
    fun `소셜 서비스가 인정하지 않으면 401을 반환하고 아무것도 만들지 않는다`() {
        val withoutIdToken =
            listOf("google", "apple").map { """{"provider":"$it","token":"good","idToken":null,"consentVersion":1}""" }

        (withoutIdToken + kakao(token = "bad", consentVersion = 1)).forEach { body ->
            signIn(body).andExpect {
                status { isUnauthorized() }
                jsonPath("$.code") { value("social_invalid") }
            }
        }

        assertNothingSaved()
    }

    @Test
    fun `서비스 이름이 틀리거나 필수 값이 빠지면 400을 반환한다`() {
        listOf(
            """{"provider":"naver","token":"good"}""",
            """{"provider":"kakao"}""",
            """{"token":"good"}""",
            """{"provider":"kakao","token":"${"a".repeat(4097)}"}""",
            """{"provider":"google","token":"good","idToken":"${"a".repeat(4097)}"}""",
        ).forEach { body ->
            signIn(body).andExpect {
                status { isBadRequest() }
                jsonPath("$.code") { value("bad_request") }
            }
        }
    }

    @Test
    fun `첫 로그인이 동시에 와도 계정은 하나만 만든다`() {
        val barrier = CyclicBarrier(2)
        val attempt =
            Callable {
                barrier.await()
                signInDirectly()
            }
        val results =
            Executors.newFixedThreadPool(2).use { executor ->
                executor.invokeAll(listOf(attempt, attempt)).map { it.get() }
            }

        assertThat(results.map { it.created }).containsExactlyInAnyOrder(true, false)
        assertThat(results.map { it.user.id }.distinct()).hasSize(1)
        assertThat(appUserRepository.findAll()).hasSize(1)
    }

    @Test
    fun `정지 중에 탈퇴한 소셜 계정으로 다시 가입하면 남은 정지가 이어진다`() {
        val bannedUntil = Instant.now().plus(Duration.ofDays(10)).truncatedTo(ChronoUnit.MICROS)
        suspendedIdentityRepository.save(
            SuspendedIdentity(
                subjectHash = hmacHasher.hash("KAKAO:$SUBJECT"),
                bannedUntil = bannedUntil,
            ),
        )

        assertThat(signInDirectly().user.writeBanUntil).isEqualTo(bannedUntil)
        assertThat(appUserRepository.findAll().single().writeBanUntil).isEqualTo(bannedUntil)
    }

    @Test
    fun `한 IP가 1분에 20번을 넘기면 429를 반환하고 다른 IP는 막지 않는다`() {
        val body = kakao(token = "bad", consentVersion = null)
        repeat(20) { signIn(body).andExpect { status { isUnauthorized() } } }

        signIn(body).andExpect {
            status { isTooManyRequests() }
            jsonPath("$.code") { value("too_many_requests") }
        }
        signIn(body, ip = "other").andExpect { status { isUnauthorized() } }
    }

    private fun assertNothingSaved() {
        assertThat(appUserRepository.findAll()).isEmpty()
        assertThat(socialAccountRepository.findAll()).isEmpty()
        assertThat(consentRepository.findAll()).isEmpty()
        assertThat(refreshTokenRepository.findAll()).isEmpty()
    }

    private fun signInDirectly(provider: SocialProvider = SocialProvider.KAKAO): SocialSignInResponse =
        accountService.signIn(provider = provider, subject = SUBJECT, consentVersion = Consent.CURRENT_VERSION)

    private fun kakao(
        token: String = "good",
        consentVersion: Int?,
    ): String = """{"provider":"kakao","token":"$token","idToken":null,"consentVersion":$consentVersion}"""

    private fun signIn(
        body: String,
        ip: String = clientIp,
    ): ResultActionsDsl =
        mvc.post("/auth/social") {
            contentType = MediaType.APPLICATION_JSON
            content = body
            with { request -> request.apply { remoteAddr = ip } }
        }

    companion object {
        private const val SUBJECT = "123456789"
    }
}
