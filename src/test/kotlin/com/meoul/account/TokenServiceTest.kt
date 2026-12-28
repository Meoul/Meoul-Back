package com.meoul.account

import com.meoul.TestcontainersConfiguration
import com.meoul.global.error.DomainException
import com.meoul.global.security.RandomToken
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.context.annotation.Import
import org.springframework.security.oauth2.jwt.JwtDecoder
import java.time.Duration
import java.time.Instant
import java.util.concurrent.Callable
import java.util.concurrent.CyclicBarrier
import java.util.concurrent.Executors
import kotlin.test.Test

// 커밋과 롤백을 그대로 확인해야 해서 테스트에 @Transactional을 걸지 않는다.
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration::class)
class TokenServiceTest(
    @Autowired private val tokenService: TokenService,
    @Autowired private val appUserRepository: AppUserRepository,
    @Autowired private val refreshTokenRepository: RefreshTokenRepository,
    @Autowired private val jwtDecoder: JwtDecoder,
) {
    private lateinit var user: AppUser

    @BeforeEach
    fun setUp() {
        user = saveUser()
    }

    @AfterEach
    fun tearDown() {
        refreshTokenRepository.deleteAll()
        appUserRepository.deleteAll()
    }

    @Test
    fun `발급하면 사용자 정보를 담고 리프레시 토큰은 해시만 저장한다`() {
        val tokens = tokenService.issue(user)
        val jwt = jwtDecoder.decode(tokens.accessToken)
        assertThat(jwt.subject).isEqualTo(user.id.toString())
        assertThat(jwt.getClaimAsString("role")).isEqualTo("USER")
        assertThat(refreshTokenRepository.findAll().map { it.tokenHash })
            .containsExactly(RandomToken.hash(tokens.refreshToken))
    }

    @Test
    fun `갱신하면 새 토큰을 주고 앞의 토큰을 폐기한다`() {
        val first = tokenService.issue(user)
        val second = tokenService.refresh(first.refreshToken)
        assertThat(second.refreshToken).isNotEqualTo(first.refreshToken)
        assertThat(isRevoked(first)).isTrue()
        assertThat(isRevoked(second)).isFalse()
    }

    @Test
    fun `이미 바뀐 토큰이 다시 오면 그 사용자의 토큰만 전부 폐기하고 커밋한다`() {
        val first = tokenService.issue(user)
        val second = tokenService.refresh(first.refreshToken)
        val otherDevice = tokenService.issue(user)
        val otherUser = tokenService.issue(saveUser())
        assertUnauthorized { tokenService.refresh(first.refreshToken) }
        assertThat(isRevoked(second)).isTrue()
        assertThat(isRevoked(otherDevice)).isTrue()
        assertThat(isRevoked(otherUser)).isFalse()
    }

    @Test
    fun `만료됐거나 없는 토큰으로는 갱신할 수 없다`() {
        refreshTokenRepository.save(
            RefreshToken.issue(
                userId = user.id,
                tokenHash = RandomToken.hash("expired"),
                now = Instant.now().minus(Duration.ofDays(61)),
            ),
        )
        assertUnauthorized { tokenService.refresh("expired") }
        assertUnauthorized { tokenService.refresh("unknown") }
    }

    @Test
    fun `같은 토큰으로 동시에 갱신하면 하나만 성공하고 남는 토큰이 없다`() {
        val first = tokenService.issue(user)
        val barrier = CyclicBarrier(2)
        val attempt =
            Callable {
                barrier.await()
                runCatching { tokenService.refresh(first.refreshToken) }
            }
        val results =
            Executors.newFixedThreadPool(2).use { executor ->
                executor.invokeAll(listOf(attempt, attempt)).map { it.get() }
            }
        assertThat(results.count { it.isSuccess }).isEqualTo(1)
        assertThat(results.mapNotNull { it.exceptionOrNull() })
            .singleElement()
            .isInstanceOf(DomainException.Unauthorized::class.java)
        assertThat(refreshTokenRepository.findAll()).allMatch {
            it.isRevoked()
        }
    }

    @Test
    fun `로그아웃하면 그 토큰만 폐기한다`() {
        val phone = tokenService.issue(user)
        val tablet = tokenService.issue(user)
        tokenService.logout(
            userId = user.id,
            refreshToken =
                phone.refreshToken,
        )
        assertThat(isRevoked(phone)).isTrue()
        assertThat(isRevoked(tablet)).isFalse()
    }

    @Test
    fun `다른 사용자의 토큰은 로그아웃시키지 않는다`() {
        val tokens = tokenService.issue(user)
        tokenService.logout(
            userId = saveUser().id,
            refreshToken =
                tokens.refreshToken,
        )
        assertThat(isRevoked(tokens)).isFalse()
    }

    private fun isRevoked(tokens: TokenResponse): Boolean =
        requireNotNull(
            refreshTokenRepository.findByTokenHash(
                RandomToken.hash(
                    tokens
                        .refreshToken,
                ),
            ),
        ).isRevoked()

    private fun assertUnauthorized(block: () -> Unit) {
        assertThatThrownBy(block).isInstanceOf(DomainException.Unauthorized::class.java)
    }

    private fun saveUser(): AppUser =
        appUserRepository.save(
            AppUser(
                role = UserRole.USER,
                authProvider = SocialProvider.KAKAO,
                createdAt = Instant.now(),
            ),
        )
}
