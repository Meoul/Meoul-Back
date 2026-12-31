package com.meoul.pocket

import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query

interface PocketItemRepository : JpaRepository<PocketItem, Long> {
    fun findByUserIdAndTrackId(
        userId: Long,
        trackId: Long,
    ): PocketItem?

    fun countByUserIdAndWaitingReasonIsNull(userId: Long): Long

    @Query("select 1 from pg_advisory_xact_lock(hashtext('pocket:' || :userId))", nativeQuery = true)
    fun lockPocket(userId: Long): Int
}
