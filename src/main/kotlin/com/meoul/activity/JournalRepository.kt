package com.meoul.activity

import org.springframework.jdbc.core.simple.JdbcClient
import org.springframework.stereotype.Repository
import java.sql.ResultSet
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.ZoneOffset

// 읽기 전용 집계라 엔티티를 거치지 않고 SQL로 바로 읽는다.
@Repository
class JournalRepository(
    private val jdbcClient: JdbcClient,
) {
    fun countTotals(
        userId: Long,
        now: Instant,
    ): JourneyTotals =
        query(
            """
            SELECT count(*) FILTER (WHERE journey_state <> 'EXCHANGED')   AS placed,
                   count(*) FILTER (WHERE journey_state = 'EXCHANGED')    AS discovered,
                   count(DISTINCT spot_name)                              AS spots,
                   count(*) FILTER (WHERE journey_state = 'STAYING')      AS staying,
                   count(*) FILTER (WHERE journey_state = 'HANDED_OVER')  AS handed_over,
                   count(*) FILTER (WHERE journey_state = 'RETURNED')     AS returned
            FROM my_record
            """,
            userId = userId,
            now = now,
        ).query { rs, _ ->
            JourneyTotals(
                placed = rs.getInt("placed"),
                discovered = rs.getInt("discovered"),
                spots = rs.getInt("spots"),
                outcomes =
                    JourneySummaryResponse.Outcomes(
                        staying = rs.getInt("staying"),
                        handedOver = rs.getInt("handed_over"),
                        returned = rs.getInt("returned"),
                    ),
            )
        }.single()

    fun findRecentRecords(
        userId: Long,
        now: Instant,
        limit: Int,
    ): List<JourneyRecordRow> =
        query(
            """
            SELECT r.*, n.body AS note_body, coalesce(n.font_key, 'handwriting') AS font_key
            FROM my_record r
            LEFT JOIN note n ON n.pin_id = r.pin_id
            ORDER BY r.happened_at DESC, r.pin_id DESC
            LIMIT :limit
            """,
            userId = userId,
            now = now,
        ).param("limit", limit)
            .query { rs, _ ->
                JourneyRecordRow(
                    pinId = rs.getLong("pin_id"),
                    trackId = rs.getLong("track_id"),
                    spotName = rs.getString("spot_name"),
                    state = JourneyState.valueOf(rs.getString("journey_state")),
                    protectedUntil = rs.getInstant("protected_until"),
                    expiresAt = rs.getInstant("expires_at"),
                    noteBody = rs.getString("note_body"),
                    fontKey = rs.getString("font_key"),
                    particleKey = rs.getString("particle_key"),
                    skinKey = rs.getString("skin_key"),
                )
            }.list()

    // 기록이 없는 달은 빠져 있다.
    fun countByMonth(
        userId: Long,
        now: Instant,
        from: Instant,
        zone: ZoneId,
    ): List<JourneySummaryResponse.Month> =
        query(
            """
            SELECT to_char(happened_at AT TIME ZONE :zone, 'YYYY-MM')   AS month,
                   count(*) FILTER (WHERE journey_state <> 'EXCHANGED') AS placed,
                   count(*) FILTER (WHERE journey_state = 'EXCHANGED')  AS discovered
            FROM my_record
            WHERE happened_at >= :from
            GROUP BY month
            """,
            userId = userId,
            now = now,
        ).param("zone", zone.id)
            .param("from", from.atOffset(ZoneOffset.UTC))
            .query { rs, _ ->
                JourneySummaryResponse.Month(
                    month = rs.getString("month"),
                    placed = rs.getInt("placed"),
                    discovered = rs.getInt("discovered"),
                )
            }.list()

    fun findTopSpots(
        userId: Long,
        now: Instant,
        limit: Int,
    ): List<JourneySummaryResponse.Ranking> =
        findRanking(
            """
            SELECT spot_name AS name, count(*) AS count
            FROM my_record
            GROUP BY spot_name
            ORDER BY count DESC, name
            LIMIT :limit
            """,
            userId = userId,
            now = now,
            limit = limit,
        )

    fun findTopArtists(
        userId: Long,
        now: Instant,
        limit: Int,
    ): List<JourneySummaryResponse.Ranking> =
        findRanking(
            """
            SELECT t.artist AS name, count(*) AS count
            FROM my_record r
            JOIN track t ON t.id = r.track_id
            GROUP BY t.artist
            ORDER BY count DESC, name
            LIMIT :limit
            """,
            userId = userId,
            now = now,
            limit = limit,
        )

    // 놓은 곳은 그 핀이 아직 머무는 동안만 지도에 보인다.
    fun findMapPoints(
        userId: Long,
        now: Instant,
    ): List<JourneyPoint> =
        query(
            """
            SELECT j.id, j.kind, j.track_id,
                   ST_Y(j.location::geometry) AS lat,
                   ST_X(j.location::geometry) AS lng
            FROM journal_place j
            LEFT JOIN my_record r ON r.pin_id = j.pin_id
            WHERE j.user_id = :userId
              AND (j.kind = 'FOUND' OR r.journey_state = 'STAYING')
            ORDER BY j.id
            """,
            userId = userId,
            now = now,
        ).query { rs, _ ->
            JourneyPoint(
                id = rs.getLong("id"),
                kind =
                    if (rs.getString("kind") == "FOUND") {
                        JourneyMapResponse.MarkerKind.FOUND
                    } else {
                        JourneyMapResponse.MarkerKind.STAYING
                    },
                trackId = rs.getLong("track_id"),
                lat = rs.getDouble("lat"),
                lng = rs.getDouble("lng"),
            )
        }.list()

    private fun findRanking(
        sql: String,
        userId: Long,
        now: Instant,
        limit: Int,
    ): List<JourneySummaryResponse.Ranking> =
        query(sql, userId = userId, now = now)
            .param("limit", limit)
            .query { rs, _ ->
                JourneySummaryResponse.Ranking(name = rs.getString("name"), count = rs.getInt("count"))
            }.list()

    private fun query(
        sql: String,
        userId: Long,
        now: Instant,
    ): JdbcClient.StatementSpec =
        jdbcClient
            .sql(MY_RECORD + sql)
            .param("userId", userId)
            .param("now", now.atOffset(ZoneOffset.UTC))

    private fun ResultSet.getInstant(column: String): Instant =
        getObject(column, OffsetDateTime::class.java).toInstant()

    companion object {
        // 여정과 지도의 수가 어긋나지 않게, 내 기록과 상태는 여기서만 정한다.
        private const val MY_RECORD = """
            WITH my_record AS (
                SELECT id AS pin_id, track_id, spot_name, protected_until, expires_at, particle_key, skin_key,
                       created_at AS happened_at,
                       CASE
                           WHEN state = 'ACTIVE' AND expires_at > :now THEN 'STAYING'
                           WHEN state = 'TAKEN' THEN 'HANDED_OVER'
                           ELSE 'RETURNED'
                       END AS journey_state
                FROM pin
                WHERE author_id = :userId AND NOT seeded
                UNION ALL
                SELECT id, track_id, spot_name, protected_until, expires_at, particle_key, skin_key,
                       ended_at,
                       'EXCHANGED'
                FROM pin
                WHERE taken_by = :userId AND state = 'TAKEN'
            )
        """
    }
}
