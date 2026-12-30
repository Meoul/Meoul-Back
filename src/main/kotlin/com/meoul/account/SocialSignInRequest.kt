package com.meoul.account

import jakarta.validation.constraints.Size

class SocialSignInRequest(
    val provider: SocialProvider,
    @field:Size(max = MAX_TOKEN_LENGTH)
    val token: String,
    @field:Size(max = MAX_TOKEN_LENGTH)
    val idToken: String?,
    val consentVersion: Int?,
) {
    companion object {
        private const val MAX_TOKEN_LENGTH = 4096
    }
}
