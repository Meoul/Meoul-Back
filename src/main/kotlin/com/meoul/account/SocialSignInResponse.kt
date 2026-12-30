package com.meoul.account

data class SocialSignInResponse(
    val accessToken: String,
    val refreshToken: String,
    val user: UserResponse,
    val created: Boolean,
)
