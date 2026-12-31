package com.meoul.account

import com.meoul.global.error.DomainException
import com.meoul.global.security.HmacHasher
import org.springframework.data.repository.findByIdOrNull
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Instant

@Service
class AccountService(
    private val appUserRepository: AppUserRepository,
    private val socialAccountRepository: SocialAccountRepository,
    private val suspendedIdentityRepository: SuspendedIdentityRepository,
    private val consentService: ConsentService,
    private val tokenService: TokenService,
    private val userService: UserService,
    private val hmacHasher: HmacHasher,
) {
    @Transactional
    fun signIn(
        provider: SocialProvider,
        subject: String,
        consentVersion: Int?,
    ): SocialSignInResponse {
        val identityHash = hmacHasher.hash("${provider.name}:$subject")
        socialAccountRepository.lockIdentity(identityHash)
        val account =
            socialAccountRepository.findByProviderAndSubject(
                provider = provider,
                subject = subject,
            )
        val user =
            if (account == null) {
                signUp(
                    provider = provider,
                    subject = subject,
                    identityHash = identityHash,
                    consentVersion = consentVersion,
                )
            } else {
                appUserRepository.findActiveByIdForUpdate(account.userId)
                    ?: throw DomainException.Unauthorized()
            }
        val tokens = tokenService.issue(user)
        return SocialSignInResponse(
            accessToken = tokens.accessToken,
            refreshToken = tokens.refreshToken,
            user = userService.getMe(user.id),
            created = account == null,
        )
    }

    private fun signUp(
        provider: SocialProvider,
        subject: String,
        identityHash: String,
        consentVersion: Int?,
    ): AppUser {
        if (consentVersion == null) throw DomainException.ConsentRequired()
        val now = Instant.now()
        val user =
            appUserRepository.save(
                AppUser(
                    role = UserRole.USER,
                    authProvider = provider,
                    createdAt = now,
                ),
            )
        socialAccountRepository.save(
            SocialAccount(
                userId = user.id,
                provider = provider,
                subject = subject,
                createdAt = now,
            ),
        )
        consentService.agree(userId = user.id, version = consentVersion)
        suspendedIdentityRepository.findByIdOrNull(identityHash)?.let {
            user.inheritWriteBan(it.bannedUntil)
        }
        return user
    }
}
