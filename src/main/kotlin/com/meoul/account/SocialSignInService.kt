package com.meoul.account

import org.springframework.stereotype.Service

@Service
class SocialSignInService(
    private val socialVerifier: SocialVerifier,
    private val accountService: AccountService,
) {
    fun signIn(request: SocialSignInRequest): SocialSignInResponse {
        val subject =
            socialVerifier.verify(
                provider = request.provider,
                token = request.token,
                idToken = request.idToken,
            )
        return accountService.signIn(
            provider = request.provider,
            subject = subject,
            consentVersion = request.consentVersion,
        )
    }
}
