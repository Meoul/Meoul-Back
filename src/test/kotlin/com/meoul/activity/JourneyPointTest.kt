package com.meoul.activity

import com.meoul.activity.JourneyMapResponse.MarkerKind
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.within
import kotlin.test.Test

class JourneyPointTest {
    @Test
    fun `점이 없으면 빈 목록이다`() {
        assertThat(JourneyPoint.toMarkers(emptyList())).isEmpty()
    }

    @Test
    fun `점이 하나면 가운데에 둔다`() {
        val marker = JourneyPoint.toMarkers(listOf(point(id = 7, lat = 37.5, lng = 127.0))).single()

        assertThat(marker.id).isEqualTo("j-7")
        assertThat(marker.x).isEqualTo(0.5)
        assertThat(marker.y).isEqualTo(0.5)
    }

    @Test
    fun `서쪽과 북쪽 끝이 0이고 동쪽과 남쪽 끝이 1이다`() {
        val (northWest, southEast, middle) =
            JourneyPoint.toMarkers(
                listOf(
                    point(id = 1, lat = 37.6, lng = 127.0),
                    point(id = 2, lat = 37.5, lng = 127.4),
                    point(id = 3, lat = 37.55, lng = 127.1),
                ),
            )

        assertThat(listOf(northWest.x, northWest.y)).containsExactly(0.0, 0.0)
        assertThat(listOf(southEast.x, southEast.y)).containsExactly(1.0, 1.0)
        assertThat(middle.x).isCloseTo(0.25, within(1e-6))
        assertThat(middle.y).isCloseTo(0.5, within(1e-6))
    }

    private fun point(
        id: Long,
        lat: Double,
        lng: Double,
    ): JourneyPoint = JourneyPoint(id = id, kind = MarkerKind.FOUND, trackId = 512, lat = lat, lng = lng)
}
