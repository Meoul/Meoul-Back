package com.meoul.account

import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import org.hibernate.annotations.JdbcTypeCode
import org.hibernate.type.SqlTypes
import java.time.Instant

@Entity
class AppUser(
    @Enumerated(EnumType.STRING)
    val role: UserRole,
    @Enumerated(EnumType.STRING)
    val authProvider: SocialProvider,
    val createdAt: Instant,
) {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long = 0

    var nickname: String? = null
        protected set

    @Enumerated(EnumType.STRING)
    var musicApp: MusicApp? = null
        protected set

    @JdbcTypeCode(SqlTypes.SMALLINT)
    var pocketCapacity: Int = 3
        protected set

    @JdbcTypeCode(SqlTypes.SMALLINT)
    var warningCount: Int = 0
        protected set

    var writeBanUntil: Instant? = null
        protected set

    @Enumerated(EnumType.STRING)
    var pendingNotice: PendingNotice? = null
        protected set

    @JdbcTypeCode(SqlTypes.SMALLINT)
    var birthYear: Int? = null
        protected set

    @Enumerated(EnumType.STRING)
    var gender: Gender? = null
        protected set

    var timeZone: String = "Asia/Seoul"
        protected set

    var withdrawnAt: Instant? = null
        protected set
}
