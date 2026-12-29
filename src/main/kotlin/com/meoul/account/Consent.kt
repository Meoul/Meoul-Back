package com.meoul.account

import com.meoul.global.error.DomainException
import jakarta.persistence.Entity
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import org.hibernate.annotations.JdbcTypeCode
import org.hibernate.type.SqlTypes
import java.time.Instant

@Entity
class Consent(
    val userId: Long,
    @JdbcTypeCode(SqlTypes.SMALLINT)
    val version: Int,
    val agreedAt: Instant,
) {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long = 0

    companion object {
        // 약관 세 문서의 버전. 약관이 바뀌면 앱과 함께 올린다.
        const val CURRENT_VERSION = 1

        fun agree(
            userId: Long,
            version: Int,
            now: Instant,
        ): Consent {
            if (version != CURRENT_VERSION) throw DomainException.ConsentOutdated()
            return Consent(userId = userId, version = version, agreedAt = now)
        }
    }
}
