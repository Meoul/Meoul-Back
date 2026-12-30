package com.meoul.account

import com.meoul.global.security.RandomToken
import jakarta.persistence.Entity
import jakarta.persistence.Id
import java.time.Instant

@Entity
class SuspendedIdentity(
    @Id
    val subjectHash: String,
    val bannedUntil: Instant,
) {
    companion object {
        fun hash(
            provider: SocialProvider,
            subject: String,
        ): String = RandomToken.hash("${provider.name}:$subject")
    }
}
