package com.meoul.activity

import org.springframework.jdbc.core.simple.JdbcClient
import org.springframework.stereotype.Repository

@Repository
class JournalPlaceRepository(
    private val jdbcClient: JdbcClient,
) {
    // ST_MakePoint는 경도, 위도 순서로 받는다.
    fun insert(
        userId: Long,
        kind: String,
        pinId: Long,
        trackId: Long,
        spotName: String,
        lat: Double,
        lng: Double,
    ) {
        jdbcClient
            .sql(
                """
                INSERT INTO journal_place (user_id, kind, pin_id, track_id, spot_name, location, created_at)
                VALUES (
                    :userId, :kind, :pinId, :trackId, :spotName,
                    ST_SetSRID(ST_MakePoint(:lng, :lat), 4326)::geography,
                    now()
                )
                """,
            ).param("userId", userId)
            .param("kind", kind)
            .param("pinId", pinId)
            .param("trackId", trackId)
            .param("spotName", spotName)
            .param("lat", lat)
            .param("lng", lng)
            .update()
    }
}
