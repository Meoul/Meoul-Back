package com.meoul.account

class SocialSignInRequest(
    val provider: SocialProvider,
    val token: String,
    val idToken: String?,
    val consentVersion: Int?,
)
