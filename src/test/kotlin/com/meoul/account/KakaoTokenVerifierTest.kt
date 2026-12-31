package com.meoul.account

import com.meoul.global.error.DomainException
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.test.web.client.MockRestServiceServer
import org.springframework.test.web.client.match.MockRestRequestMatchers.header
import org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo
import org.springframework.test.web.client.response.MockRestResponseCreators.withStatus
import org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess
import org.springframework.web.client.RestClient
import kotlin.test.Test

class KakaoTokenVerifierTest {
    private val builder = RestClient.builder()
    private val kakao = MockRestServiceServer.bindTo(builder).build()
    private val verifier =
        KakaoTokenVerifier(
            externalRestClient = builder.build(),
            properties =
                SocialAuthProperties(
                    kakao = SocialAuthProperties.Kakao(appId = 1234),
                    google = SocialAuthProperties.Google(clientIds = listOf("google")),
                    apple = SocialAuthProperties.Apple(audiences = listOf("apple")),
                ),
        )

    @Test
    fun `우리 앱의 토큰이면 카카오 회원번호를 반환한다`() {
        kakao
            .expect(requestTo(KakaoTokenVerifier.TOKEN_INFO_URL))
            .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer kakao-token"))
            .andRespond(withSuccess(tokenInfo(appId = 1234), MediaType.APPLICATION_JSON))

        assertThat(verifier.verify("kakao-token")).isEqualTo("123456789")
        kakao.verify()
    }

    @Test
    fun `다른 앱의 토큰이면 거절한다`() {
        kakao
            .expect(requestTo(KakaoTokenVerifier.TOKEN_INFO_URL))
            .andRespond(withSuccess(tokenInfo(appId = 9999), MediaType.APPLICATION_JSON))

        assertRejected()
    }

    @Test
    fun `카카오가 거절하거나 장애면 로그인에 실패한다`() {
        listOf(HttpStatus.UNAUTHORIZED, HttpStatus.BAD_REQUEST, HttpStatus.INTERNAL_SERVER_ERROR).forEach { status ->
            kakao.reset()
            kakao.expect(requestTo(KakaoTokenVerifier.TOKEN_INFO_URL)).andRespond(withStatus(status))

            assertRejected()
        }
    }

    @Test
    fun `토큰에 쓸 수 없는 글자가 있으면 카카오를 부르지 않고 거절한다`() {
        listOf("", "두글자", "a\nb").forEach { assertRejected(it) }
    }

    private fun assertRejected(accessToken: String = "kakao-token") {
        assertThatThrownBy { verifier.verify(accessToken) }.isInstanceOf(DomainException.SocialInvalid::class.java)
    }

    private fun tokenInfo(appId: Long): String = """{"id":123456789,"expires_in":7199,"app_id":$appId}"""
}
