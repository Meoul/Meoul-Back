package com.meoul.account

import com.meoul.global.error.DomainException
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

    fun changeNickname(nickname: String) {
        if (!NICKNAME.matches(nickname)) throw DomainException.NicknameInvalid()
        this.nickname = nickname
    }

    fun changeMusicApp(musicApp: MusicApp) {
        this.musicApp = musicApp
    }

    // 하나만 바꾸는 길은 없다. null은 지운다는 뜻이다.
    fun changeDemographics(
        birthYear: Int?,
        gender: Gender?,
        currentYear: Int,
    ) {
        if (birthYear != null && currentYear - birthYear !in ALLOWED_AGES) {
            throw DomainException.BirthYearInvalid()
        }
        this.birthYear = birthYear
        this.gender = gender
    }

    fun takeNotice(): PendingNotice? = pendingNotice.also { pendingNotice = null }

    fun inheritWriteBan(until: Instant) {
        writeBanUntil = until
    }

    fun writeBanUntilAt(now: Instant): Instant? = writeBanUntil?.takeIf { it > now }

    companion object {
        private val NICKNAME = Regex("[가-힣a-zA-Z0-9]{2,10}")
        private val ALLOWED_AGES = 14..99
    }
}
