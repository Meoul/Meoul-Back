package com.meoul.account

import org.assertj.core.api.Assertions.assertThat
import org.mockito.BDDMockito.given
import org.mockito.Mockito.mock
import kotlin.test.Test

class SocialVerifierTest {
    private val kakao = mock(KakaoTokenVerifier::class.java)
    private val google = mock(IdTokenVerifier::class.java)
    private val apple = mock(IdTokenVerifier::class.java)
    private val verifier =
        SocialVerifier(
            kakaoTokenVerifier = kakao,
            googleIdTokenVerifier = google,
            appleIdTokenVerifier = apple,
        )

    @Test
    fun `소셜 서비스마다 자기 검증기로 확인한다`() {
        given(kakao.verify("token")).willReturn("kakao-user")
        given(google.verify("id-token")).willReturn("google-user")
        given(apple.verify("id-token")).willReturn("apple-user")

        assertThat(verify(SocialProvider.KAKAO)).isEqualTo("kakao-user")
        assertThat(verify(SocialProvider.GOOGLE)).isEqualTo("google-user")
        assertThat(verify(SocialProvider.APPLE)).isEqualTo("apple-user")
    }

    private fun verify(provider: SocialProvider): String =
        verifier.verify(provider = provider, token = "token", idToken = "id-token")
}
