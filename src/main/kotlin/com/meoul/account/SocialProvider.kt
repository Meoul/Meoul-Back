package com.meoul.account
import com.fasterxml.jackson.annotation.JsonProperty

enum class SocialProvider {
    @JsonProperty("kakao")
    KAKAO,

    @JsonProperty("google")
    GOOGLE,

    @JsonProperty("apple")
    APPLE,
}
