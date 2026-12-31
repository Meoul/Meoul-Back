package com.meoul.pocket

import com.meoul.global.error.DomainException
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import java.time.Instant

@Entity
class PocketItem(
    val userId: Long,
    val trackId: Long,
    val spotName: String?,
    @Enumerated(EnumType.STRING)
    val source: PocketSource,
    waitingReason: WaitingReason?,
    val acquiredAt: Instant,
    val skinKey: String?,
    val particleKey: String?,
) {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long = 0

    @Enumerated(EnumType.STRING)
    var waitingReason: WaitingReason? = waitingReason
        protected set

    fun isWaiting(): Boolean = waitingReason != null

    fun keep() {
        if (!isWaiting()) throw DomainException.BadRequest()
        waitingReason = null
    }

    companion object {
        fun fromSearch(
            userId: Long,
            trackId: Long,
            now: Instant,
        ): PocketItem =
            PocketItem(
                userId = userId,
                trackId = trackId,
                spotName = null,
                source = PocketSource.SEARCH,
                waitingReason = null,
                acquiredAt = now,
                skinKey = null,
                particleKey = null,
            )
    }
}
