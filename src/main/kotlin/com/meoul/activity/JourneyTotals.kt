package com.meoul.activity

data class JourneyTotals(
    val placed: Int,
    val discovered: Int,
    val spots: Int,
    val outcomes: JourneySummaryResponse.Outcomes,
)
