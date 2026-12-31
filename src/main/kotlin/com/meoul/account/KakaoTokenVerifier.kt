package com.meoul.account

import com.fasterxml.jackson.annotation.JsonProperty
import com.meoul.global.error.DomainException
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Component
import org.springframework.web.client.RestClient
import org.springframework.web.client.RestClientException

@Component
class KakaoTokenVerifier(
    private val externalRestClient: RestClient,
    private val properties: SocialAuthProperties,
) {
    private val log = LoggerFactory.getLogger(javaClass)

    fun verify(accessToken: String): String {
        // 헤더에 넣을 수 없는 글자가 있으면 토큰 원문이 담긴 예외가 나므로 먼저 거른다.
        if (!HEADER_SAFE.matches(accessToken)) throw DomainException.SocialInvalid()
        val info = fetchTokenInfo(accessToken)
        // 다른 앱이 받은 카카오 토큰으로 로그인하는 것을 막는다.
        if (info == null || info.appId != properties.kakao.appId) throw DomainException.SocialInvalid()
        return info.id.toString()
    }

    private fun fetchTokenInfo(accessToken: String): TokenInfo? =
        try {
            externalRestClient
                .get()
                .uri(TOKEN_INFO_URL)
                .headers { it.setBearerAuth(accessToken) }
                .retrieve()
                .body(TokenInfo::class.java)
        } catch (e: RestClientException) {
            log.warn("Kakao token rejected: {}", e.javaClass.simpleName)
            throw DomainException.SocialInvalid()
        }

    private data class TokenInfo(
        val id: Long,
        @JsonProperty("app_id")
        val appId: Long,
    )

    companion object {
        const val TOKEN_INFO_URL = "https://kapi.kakao.com/v1/user/access_token_info"
        private val HEADER_SAFE = Regex("[!-~]+")
    }
}
