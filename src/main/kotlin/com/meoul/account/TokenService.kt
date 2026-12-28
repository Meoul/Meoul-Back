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
        val tokenHash = RandomToken.hash(refreshToken)
        // 갱신과 같은 순서로 회원 행을 먼저 잠가, 동시에 온 갱신이 끝난 뒤의 상태를 본다.
        val user = appUserRepository.findByRefreshTokenHashForUpdate(tokenHash) ?: return
        if (user.id != userId) return
        val token = refreshTokenRepository.findByTokenHash(tokenHash) ?: return
        val now = Instant.now()

        // 이미 갱신된 토큰이면 새로 발급된 토큰이 남지 않게 전부 폐기한다.
        if (token.isRevoked()) {
            refreshTokenRepository.revokeAllByUserId(userId = userId, now = now)
            return
        }
        token.revoke(now)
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
