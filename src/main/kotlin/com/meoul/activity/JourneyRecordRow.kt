package com.meoul.activity

import java.time.Duration
import java.time.Instant

// 여정 조회 결과의 한 줄이다.
data class JourneyRecordRow(
    val pinId: Long,
    val trackId: Long,
    val spotName: String,
    val state: JourneyState,
    val protectedUntil: Instant,
    val expiresAt: Instant,
    val noteBody: String?,
    val fontKey: String,
    val particleKey: String,
    val skinKey: String,
) {
    fun toResponse(now: Instant): JourneySummaryResponse.Record {
        val staying = state == JourneyState.STAYING
        // 가져온 핀은 남의 것이라 쪽지와 꾸미기를 싣지 않는다.
        val mine = state != JourneyState.EXCHANGED
        return JourneySummaryResponse.Record(
            id = pinId.toString(),
            track = null,
            spotName = spotName,
            state = state,
            daysLeft = if (staying) daysLeftAt(now) else null,
            protected = staying && now < protectedUntil,
            noteBody = if (mine) noteBody else null,
            look =
                if (mine) {
                    JourneySummaryResponse.Look(
                        fontKey = fontKey,
                        particleKey = particleKey,
                        skinKey = skinKey,
                    )
                } else {
                    null
                },
        )
    }

    // 하루가 안 남아도 아직 머무는 중이므로 0이 아니라 1이 되게 올림한다.
    private fun daysLeftAt(now: Instant): Int {
        val left = Duration.between(now, expiresAt)
        val days = left.toDays()
        return (if (left > Duration.ofDays(days)) days + 1 else days).toInt()
    }
}
