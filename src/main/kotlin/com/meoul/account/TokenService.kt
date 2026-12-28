package com.meoul.account
import com.meoul.global.error.DomainException
import com.meoul.global.security.AccessTokenIssuer
import com.meoul.global.security.RandomToken
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Instant

@Service
class TokenService(
    private val appUserRepository: AppUserRepository,
    private val refreshTokenRepository: RefreshTokenRepository,
    private val accessTokenIssuer: AccessTokenIssuer,
) {
    @Transactional
    fun issue(user: AppUser): TokenResponse =
        createTokens(
            user,
            Instant.now(),
        )

    // 재사용을 막은 폐기 기록이 401과 함께 롤백되면 안 된다.
    @Transactional(noRollbackFor = [DomainException.Unauthorized::class])
    fun refresh(refreshToken: String): TokenResponse {
        val tokenHash = RandomToken.hash(refreshToken)
// 같은 회원의 갱신과 전체 폐기가 겹치지 않게 회원 행을 먼저 잠근다.
        val user =
            appUserRepository.findByRefreshTokenHashForUpdate(tokenHash)
                ?: throw DomainException.Unauthorized()
        val token =
            refreshTokenRepository.findByTokenHash(tokenHash)
                ?: throw DomainException.Unauthorized()
        val now = Instant.now()
        if (token.isRevoked()) {
            refreshTokenRepository.revokeAllByUserId(
                userId = user.id,
                now =
                now,
            )
            throw DomainException.Unauthorized()
        }
        if (token.isExpiredAt(now)) {
            throw DomainException.Unauthorized()
        }
        token.revoke(now)
        return createTokens(user, now)
    }

    @Transactional
    fun logout(
        userId: Long,
        refreshToken: String,
    ) {
        refreshTokenRepository
            .findByTokenHash(RandomToken.hash(refreshToken))
            ?.takeIf { it.userId == userId }
            ?.revoke(Instant.now())
    }

    private fun createTokens(
        user: AppUser,
        now: Instant,
    ): TokenResponse {
        val refreshToken = RandomToken.generate()
        refreshTokenRepository.save(
            RefreshToken.issue(
                userId = user.id,
                tokenHash = RandomToken.hash(refreshToken),
                now = now,
            ),
        )
        return TokenResponse(
            accessToken =
                accessTokenIssuer.issue(
                    userId = user.id,
                    role =
                        user.role.name,
                    now = now,
                ),
            refreshToken = refreshToken,
        )
    }
}
