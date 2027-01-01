package com.meoul.activity

import com.meoul.global.security.CurrentUserId
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/journal")
class JournalController(
    private val journalService: JournalService,
) {
    @GetMapping("/summary")
    fun summary(
        @CurrentUserId userId: Long,
    ): JourneySummaryResponse = journalService.summary(userId)

    @GetMapping("/map")
    fun map(
        @CurrentUserId userId: Long,
    ): JourneyMapResponse = journalService.map(userId)
}
