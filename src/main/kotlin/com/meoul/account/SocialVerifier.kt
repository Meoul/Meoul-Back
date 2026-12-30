package com.meoul.account

import com.meoul.global.error.DomainException
import org.springframework.beans.factory.annotation.Qualifier
import org.springframework.stereotype.Component

@Component
class SocialVerifier(
    private val kakaoTokenVerifier: KakaoTokenVerifier,
    @Qualifier("googleIdTokenVerifier") private val googleIdTokenVerifier: IdTokenVerifier,
    @Qualifier("appleIdTokenVerifier") private val appleIdTokenVerifier: IdTokenVerifier,
) {
    fun verify(
        provider: SocialProvider,
        token: String,
        idToken: String?,
    ): String =
        when (provider) {
            SocialProvider.KAKAO -> kakaoTokenVerifier.verify(token)
            SocialProvider.GOOGLE ->
                googleIdTokenVerifier.verify(
                    idToken
                        ?: throw DomainException.SocialInvalid(),
                )
            SocialProvider.APPLE ->
                appleIdTokenVerifier.verify(
                    idToken
                        ?: throw DomainException.SocialInvalid(),
                )
        }
}
