package com.meoul.activity

import org.assertj.core.api.Assertions.assertThat
import java.time.Duration
import java.time.Instant
import kotlin.test.Test

class JourneyRecordRowTest {
    private val now = Instant.parse("2027-01-05T00:00:00Z")

    @Test
    fun `남은 날은 올림해서 마지막 날에도 1이다`() {
        assertThat(daysLeft(Duration.ofDays(7))).isEqualTo(7)
        assertThat(daysLeft(Duration.ofDays(4).plusMillis(1))).isEqualTo(5)
        assertThat(daysLeft(Duration.ofMinutes(1))).isEqualTo(1)
    }

    @Test
    fun `보호 시간이 남은 핀만 보호 중이다`() {
        assertThat(row(protectedFor = Duration.ofMinutes(1)).toResponse(now).protected).isTrue()
        assertThat(row(protectedFor = Duration.ZERO).toResponse(now).protected).isFalse()
    }

    @Test
    fun `끝난 핀은 남은 날이 없고 보호 중도 아니다`() {
        val response = row(state = JourneyState.HANDED_OVER, protectedFor = Duration.ofMinutes(1)).toResponse(now)

        assertThat(response.daysLeft).isNull()
        assertThat(response.protected).isFalse()
        assertThat(response.noteBody).isEqualTo("쪽지")
    }

    @Test
    fun `가져온 핀에는 남의 쪽지와 꾸미기를 싣지 않는다`() {
        val response = row(state = JourneyState.EXCHANGED).toResponse(now)

        assertThat(response.noteBody).isNull()
        assertThat(response.look).isNull()
    }

    private fun daysLeft(left: Duration): Int? = row(expiresIn = left).toResponse(now).daysLeft

    private fun row(
        state: JourneyState = JourneyState.STAYING,
        protectedFor: Duration = Duration.ZERO,
        expiresIn: Duration = Duration.ofDays(7),
    ): JourneyRecordRow =
        JourneyRecordRow(
            pinId = 88,
            trackId = 512,
            spotName = "서울숲",
            state = state,
            protectedUntil = now.plus(protectedFor),
            expiresAt = now.plus(expiresIn),
            noteBody = "쪽지",
            fontKey = "handwriting",
            particleKey = "bubble",
            skinKey = "basic",
        )
}
