package com.meoul.activity

import org.assertj.core.api.Assertions.assertThat
import kotlin.test.Test

class NotificationContentTest {
    @Test
    fun `본문은 자리와 곡까지만 담는다`() {
        val content =
            NotificationContent.replied(
                spotName = "성수역 3번 출구",
                trackTitle = "seasons",
                trackId = 1,
                noteReadId = 2,
            )
        assertThat(content.title).isEqualTo("답장이 왔어요")
        assertThat(content.body).isEqualTo("성수역 3번 출구 · seasons")
    }

    @Test
    fun `이어진 자리에 쪽지가 있는지에 따라 문구가 다르다`() {
        assertThat(continued(hasNote = true).title).isEqualTo("당신이 머문 자리에 새 쪽지가 이어졌어요")
        assertThat(continued(hasNote = false).title).isEqualTo("당신이 머문 자리에 새 노래가 이어졌어요")
    }

    @Test
    fun `긴 곡 제목은 이모지를 깨뜨리지 않고 120자로 줄인다`() {
        val body =
            NotificationContent
                .taken(
                    spotName = "가".repeat(40),
                    trackTitle = "🎵".repeat(300),
                    trackId = 1,
                ).body
        assertThat(body.codePointCount(0, body.length)).isEqualTo(120)
        assertThat(body).endsWith("🎵…")
    }

    private fun continued(hasNote: Boolean): NotificationContent =
        NotificationContent.continued(
            spotName = "서울숲",
            trackTitle = "seasons",
            trackId = 1,
            hasNote = hasNote,
        )
}
