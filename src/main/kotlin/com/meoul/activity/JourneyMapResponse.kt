package com.meoul.activity

import com.fasterxml.jackson.annotation.JsonValue

data class JourneyMapResponse(
    val spots: Int,
    val placed: Int,
    val discovered: Int,
    val markers: List<Marker>,
) {
    data class Marker(
        val id: String,
        val kind: MarkerKind,
        val x: Double,
        val y: Double,
        // 곡을 조회하는 Service가 생기면 그 응답 타입으로 바꾼다. 그 전까지는 늘 null이다.
        val track: Nothing?,
    )

    enum class MarkerKind(
        @get:JsonValue
        val value: String,
    ) {
        STAYING("staying"),
        FOUND("found"),
    }
}
