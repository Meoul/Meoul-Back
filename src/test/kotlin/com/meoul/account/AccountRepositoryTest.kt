package com.meoul.account

import com.meoul.TestcontainersConfiguration
import jakarta.persistence.EntityManager
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.annotation.Import
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.data.repository.findByIdOrNull
import org.springframework.transaction.annotation.Transactional
import java.time.Instant

@SpringBootTest
@Import(TestcontainersConfiguration::class)
@Transactional
class AccountRepositoryTest(
    @Autowired private val appUserRepository: AppUserRepository,
    @Autowired private val socialAccountRepository: SocialAccountRepository,
    @Autowired private val refreshTokenRepository: RefreshTokenRepository,
    @Autowired private val consentRepository: ConsentRepository,
    @Autowired private val entityManager: EntityManager,
) {
    @Test
    fun `저장한 소셜 계정을 provider와 subject로 다시 찾는다`() {
        val user = saveUser()
        val saved = socialAccountRepository.saveAndFlush(kakaoAccount(userId = user.id))
        entityManager.clear()

        val found = socialAccountRepository.findByProviderAndSubject(SocialProvider.KAKAO, "kakao-1")

        assertThat(found?.id).isEqualTo(saved.id)
        assertThat(found?.userId).isEqualTo(user.id)
    }

    @Test
    fun `같은 소셜 계정을 두 번 저장하면 실패한다`() {
        val user = saveUser()
        socialAccountRepository.saveAndFlush(kakaoAccount(userId = user.id))

        assertThatThrownBy { socialAccountRepository.saveAndFlush(kakaoAccount(userId = user.id)) }
            .isInstanceOf(DataIntegrityViolationException::class.java)
            .hasMessageContaining("social_account_provider_subject_key")
    }

    @Test
    fun `회원을 저장하면 보관함 칸 3, 서울 시간대로 시작한다`() {
        val user = saveUser()
        entityManager.clear()

        val found = appUserRepository.findByIdOrNull(user.id)

        assertThat(found?.pocketCapacity).isEqualTo(3)
        assertThat(found?.timeZone).isEqualTo("Asia/Seoul")
    }

    @Test
    fun `저장한 리프레시 토큰을 해시로 다시 찾는다`() {
        val user = saveUser()
        val now = Instant.now()
        val saved =
            refreshTokenRepository.saveAndFlush(
                RefreshToken(
                    userId = user.id,
                    tokenHash = "hash-1",
                    expiresAt = now.plusSeconds(60),
                    createdAt = now,
                ),
            )
        entityManager.clear()

        val found = refreshTokenRepository.findByTokenHash("hash-1")

        assertThat(found?.id).isEqualTo(saved.id)
        assertThat(found?.userId).isEqualTo(user.id)
    }

    @Test
    fun `저장한 동의를 id로 다시 읽는다`() {
        val user = saveUser()
        val saved =
            consentRepository.saveAndFlush(
                Consent(
                    userId = user.id,
                    version = 1,
                    agreedAt = Instant.now(),
                ),
            )
        entityManager.clear()

        val found = consentRepository.findByIdOrNull(saved.id)

        assertThat(found?.userId).isEqualTo(user.id)
        assertThat(found?.version).isEqualTo(1)
    }

    private fun saveUser(): AppUser =
        appUserRepository.saveAndFlush(
            AppUser(
                role = UserRole.USER,
                authProvider = SocialProvider.KAKAO,
                createdAt = Instant.now(),
            ),
        )

    private fun kakaoAccount(userId: Long): SocialAccount =
        SocialAccount(
            userId = userId,
            provider = SocialProvider.KAKAO,
            subject = "kakao-1",
            createdAt = Instant.now(),
        )
}
