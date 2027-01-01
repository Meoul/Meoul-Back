package com.meoul.activity

data class JourneySummaryResponse(
    val placed: Int,
    val discovered: Int,
    val spots: Int,
    val records: List<Record>,
    val monthly: List<Month>,
    val outcomes: Outcomes,
    val topSpots: List<Ranking>,
    val topArtists: List<Ranking>,
) {
    data class Record(
        val id: String,
        // 곡을 조회하는 Service가 생기면 그 응답 타입으로 바꾼다. 그 전까지는 늘 null이다.
        val track: Nothing?,
        val spotName: String,
        val state: JourneyState,
        val daysLeft: Int?,
        val protected: Boolean,
        val noteBody: String?,
        val look: Look?,
    )

    data class Look(
        val fontKey: String,
        val particleKey: String,
        val skinKey: String,
    )

    data class Month(
        val month: String,
        val placed: Int,
        val discovered: Int,
    )

    data class Outcomes(
        val staying: Int,
        val handedOver: Int,
        val returned: Int,
    )

    data class Ranking(
        val name: String,
        val count: Int,
    )
}
