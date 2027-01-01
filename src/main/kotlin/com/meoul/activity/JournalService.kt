package com.meoul.activity

import com.meoul.account.UserService
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId

@Service
class JournalService(
    private val journalRepository: JournalRepository,
    private val userService: UserService,
) {
    @Transactional(readOnly = true)
    fun summary(userId: Long): JourneySummaryResponse {
        val zone = userService.getTimeZone(userId)
        val now = Instant.now()
        val totals = journalRepository.countTotals(userId = userId, now = now)
        return JourneySummaryResponse(
            placed = totals.placed,
            discovered = totals.discovered,
            spots = totals.spots,
            records =
                journalRepository
                    .findRecentRecords(userId = userId, now = now, limit = RECORD_LIMIT)
                    .map { it.toResponse(now) },
            monthly = monthly(userId = userId, now = now, zone = zone),
            outcomes = totals.outcomes,
            topSpots = journalRepository.findTopSpots(userId = userId, now = now, limit = RANKING_LIMIT),
            topArtists = journalRepository.findTopArtists(userId = userId, now = now, limit = RANKING_LIMIT),
        )
    }

    @Transactional(readOnly = true)
    fun map(userId: Long): JourneyMapResponse {
        userService.requireActive(userId)
        val now = Instant.now()
        val totals = journalRepository.countTotals(userId = userId, now = now)
        return JourneyMapResponse(
            spots = totals.spots,
            placed = totals.placed,
            discovered = totals.discovered,
            markers = JourneyPoint.toMarkers(journalRepository.findMapPoints(userId = userId, now = now)),
        )
    }

    // 기록이 없는 달도 0으로 채워 늘 6개월을 준다.
    private fun monthly(
        userId: Long,
        now: Instant,
        zone: ZoneId,
    ): List<JourneySummaryResponse.Month> {
        val thisMonth = YearMonth.from(now.atZone(zone))
        val firstMonth = thisMonth.minusMonths(MONTH_COUNT - 1)
        val counted =
            journalRepository
                .countByMonth(
                    userId = userId,
                    now = now,
                    from = firstMonth.atDay(1).atStartOfDay(zone).toInstant(),
                    zone = zone,
                ).associateBy { it.month }
        return (0 until MONTH_COUNT).map { offset ->
            val month = firstMonth.plusMonths(offset).toString()
            counted[month] ?: JourneySummaryResponse.Month(month = month, placed = 0, discovered = 0)
        }
    }

    companion object {
        private const val RECORD_LIMIT = 30
        private const val RANKING_LIMIT = 3
        private const val MONTH_COUNT = 6L
    }
}
