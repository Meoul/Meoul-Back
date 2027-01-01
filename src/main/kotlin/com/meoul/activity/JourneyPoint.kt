package com.meoul.activity

// 위경도는 서버 안에서만 쓴다. 응답에는 비율로 바꾼 값만 나간다.
data class JourneyPoint(
    val id: Long,
    val kind: JourneyMapResponse.MarkerKind,
    val trackId: Long,
    val lat: Double,
    val lng: Double,
) {
    companion object {
        fun toMarkers(points: List<JourneyPoint>): List<JourneyMapResponse.Marker> {
            if (points.isEmpty()) return emptyList()
            val west = points.minOf { it.lng }
            val east = points.maxOf { it.lng }
            val south = points.minOf { it.lat }
            val north = points.maxOf { it.lat }
            return points.map {
                JourneyMapResponse.Marker(
                    id = "j-${it.id}",
                    kind = it.kind,
                    x = ratio(distance = it.lng - west, width = east - west),
                    // 화면의 y는 아래로 갈수록 커지므로 북쪽 끝이 0이다.
                    y = ratio(distance = north - it.lat, width = north - south),
                    track = null,
                )
            }
        }

        // 점이 하나뿐이거나 한 줄로 서면 나눌 폭이 없어 가운데에 둔다.
        private fun ratio(
            distance: Double,
            width: Double,
        ): Double = if (width == 0.0) 0.5 else distance / width
    }
}
