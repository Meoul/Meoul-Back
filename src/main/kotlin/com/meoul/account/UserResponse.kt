package com.meoul.account

import java.time.Instant

data class UserResponse(
    val id: String,
    val authProvider: SocialProvider,
    val pocketCapacity: Int,
    val musicApp: MusicApp?,
    val isAdmin: Boolean,
    val writeBanUntil: Instant?,
    val nickname: String?,
    val birthYear: Int?,
    val gender: Gender?,
    val notice: PendingNotice?,
) {
    companion object {
        fun of(
            user: AppUser,
            notice: PendingNotice?,
        ): UserResponse =
            UserResponse(
                id = user.id.toString(),
                authProvider = user.authProvider,
                pocketCapacity = user.pocketCapacity,
                musicApp = user.musicApp,
                isAdmin = user.role == UserRole.ADMIN,
                writeBanUntil = user.writeBanUntilAt(Instant.now()),
                nickname = user.nickname,
                birthYear = user.birthYear,
                gender = user.gender,
                notice = notice,
            )
    }
}
