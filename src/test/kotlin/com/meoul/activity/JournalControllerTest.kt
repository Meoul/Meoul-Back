package com.meoul.activity

import com.meoul.TestcontainersConfiguration
import com.meoul.account.AppUser
import com.meoul.account.AppUserRepository
import com.meoul.account.RefreshTokenRepository
import com.meoul.account.SocialProvider
import com.meoul.account.TokenService
import com.meoul.account.UserRole
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.hamcrest.Matchers.contains
import org.hamcrest.Matchers.hasSize
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.context.annotation.Import
import org.springframework.http.HttpHeaders
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.json.JsonCompareMode
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.ResultActionsDsl
import org.springframework.test.web.servlet.get
import org.springframework.transaction.IllegalTransactionStateException
import org.springframework.transaction.support.TransactionTemplate
import java.time.Duration
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZoneOffset
import kotlin.test.Test

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration::class)
class JournalControllerTest(
    @Autowired private val mvc: MockMvc,
    @Autowired private val tokenService: TokenService,
    @Autowired private val journalPlaceService: JournalPlaceService,
    @Autowired private val appUserRepository: AppUserRepository,
    @Autowired private val refreshTokenRepository: RefreshTokenRepository,
    @Autowired private val transactionTemplate: TransactionTemplate,
    @Autowired private val jdbcTemplate: JdbcTemplate,
) {
    private val now = Instant.now()
    private lateinit var user: AppUser
    private lateinit var other: AppUser
    private lateinit var accessToken: String
    private var trackId = 0L

    @BeforeEach
    fun setUp() {
        user = saveUser()
        other = saveUser()
        accessToken = tokenService.issue(user).accessToken
        trackId = insertTrack("wave to earth")
    }

    @AfterEach
    fun tearDown() {
        listOf("journal_place", "note", "pin", "track").forEach { jdbcTemplate.update("DELETE FROM $it") }
        refreshTokenRepository.deleteAll()
        appUserRepository.deleteAll()
    }

    @Test
    fun `기록이 없으면 0과 빈 목록, 0으로 채운 6개월을 반환한다`() {
        val thisMonth = YearMonth.now(KOREA)
        val months = (5L downTo 0L).map { thisMonth.minusMonths(it).toString() }

        summary().andExpect {
            status { isOk() }
            jsonPath("$.placed") { value(0) }
            jsonPath("$.discovered") { value(0) }
            jsonPath("$.spots") { value(0) }
            jsonPath("$.records") { isEmpty() }
            jsonPath("$.monthly[*].month") { value(contains(*months.toTypedArray())) }
            jsonPath("$.monthly[*].placed") { value(contains(0, 0, 0, 0, 0, 0)) }
            jsonPath("$.topSpots") { isEmpty() }
            jsonPath("$.topArtists") { isEmpty() }
        }
        map().andExpect {
            status { isOk() }
            content {
                json("""{"spots":0,"placed":0,"discovered":0,"markers":[]}""", JsonCompareMode.STRICT)
            }
        }
    }

    @Test
    fun `머무는 핀을 명세와 같은 모양으로 반환한다`() {
        val pinId =
            insertPin(protectedUntil = now.plus(Duration.ofMinutes(5)), expiresAt = now.plus(Duration.ofDays(5)))
        insertNote(pinId = pinId, body = "고가도로에 빠져나온 초록일", fontKey = "pen")
        val month = YearMonth.now(KOREA)

        summary().andExpect {
            status { isOk() }
            content {
                json(
                    """
                    {
                      "placed": 1,
                      "discovered": 0,
                      "spots": 1,
                      "records": [
                        {
                          "id": "$pinId",
                          "track": null,
                          "spotName": "서울숲",
                          "state": "staying",
                          "daysLeft": 5,
                          "protected": true,
                          "noteBody": "고가도로에 빠져나온 초록일",
                          "look": { "fontKey": "pen", "particleKey": "firefly", "skinKey": "basic" }
                        }
                      ],
                      "monthly": [
                        { "month": "${month.minusMonths(5)}", "placed": 0, "discovered": 0 },
                        { "month": "${month.minusMonths(4)}", "placed": 0, "discovered": 0 },
                        { "month": "${month.minusMonths(3)}", "placed": 0, "discovered": 0 },
                        { "month": "${month.minusMonths(2)}", "placed": 0, "discovered": 0 },
                        { "month": "${month.minusMonths(1)}", "placed": 0, "discovered": 0 },
                        { "month": "$month", "placed": 1, "discovered": 0 }
                      ],
                      "outcomes": { "staying": 1, "handedOver": 0, "returned": 0 },
                      "topSpots": [ { "name": "서울숲", "count": 1 } ],
                      "topArtists": [ { "name": "wave to earth", "count": 1 } ]
                    }
                    """.trimIndent(),
                    JsonCompareMode.STRICT,
                )
            }
        }
    }

    @Test
    fun `핀마다 지금 상태를 판정하고 상태별로 센다`() {
        insertPin(createdAt = now.minusSeconds(60))
        insertPin(createdAt = now.minusSeconds(50), expiresAt = now.minusSeconds(1))
        insertPin(createdAt = now.minusSeconds(40), state = "RETURNED")
        insertPin(createdAt = now.minusSeconds(30), state = "WITHDRAWN")
        insertPin(createdAt = now.minusSeconds(20), state = "TAKEN", takenBy = other.id)
        insertPin(authorId = other.id, state = "TAKEN", takenBy = user.id, endedAt = now.minusSeconds(10))

        summary().andExpect {
            jsonPath("$.placed") { value(5) }
            jsonPath("$.discovered") { value(1) }
            jsonPath("$.outcomes.staying") { value(1) }
            jsonPath("$.outcomes.handedOver") { value(1) }
            jsonPath("$.outcomes.returned") { value(3) }
            jsonPath("$.records[*].state") {
                value(contains("exchanged", "handedOver", "returned", "returned", "returned", "staying"))
            }
        }
    }

    @Test
    fun `남의 핀과 운영자가 심은 핀은 놓은 수에 세지 않는다`() {
        insertPin(authorId = other.id)
        insertPin(seeded = true)

        summary().andExpect {
            jsonPath("$.placed") { value(0) }
            jsonPath("$.records") { isEmpty() }
            jsonPath("$.topSpots") { isEmpty() }
        }
    }

    @Test
    fun `운영자가 심은 핀도 내가 가져오면 발견한 수에 센다`() {
        insertPin(authorId = other.id, seeded = true, state = "TAKEN", takenBy = user.id)

        summary().andExpect { jsonPath("$.discovered") { value(1) } }
    }

    @Test
    fun `가져온 핀에는 남의 쪽지와 꾸미기가 없다`() {
        val pinId = insertPin(authorId = other.id, state = "TAKEN", takenBy = user.id)
        insertNote(pinId = pinId, body = "남의 쪽지")

        summary().andExpect {
            jsonPath("$.records[0].state") { value("exchanged") }
            jsonPath("$.records[0].noteBody") { value(null) }
            jsonPath("$.records[0].look") { value(null) }
        }
    }

    @Test
    fun `신고로 가려진 내 쪽지도 나에게는 그대로 보인다`() {
        val pinId = insertPin()
        insertNote(pinId = pinId, body = "내 쪽지", hidden = true)

        summary().andExpect { jsonPath("$.records[0].noteBody") { value("내 쪽지") } }
    }

    @Test
    fun `최근 30개만 싣고 집계는 전체로 센다`() {
        val ids = (1..31L).map { insertPin(createdAt = now.minusSeconds(it)).toString() }

        summary().andExpect {
            jsonPath("$.placed") { value(31) }
            jsonPath("$.records") { value(hasSize<Any>(30)) }
            jsonPath("$.records[*].id") { value(contains(*ids.take(30).toTypedArray())) }
        }
    }

    @Test
    fun `월별 집계는 한국 시간 달로 나누고 6개월 전은 뺀다`() {
        val thisMonth = YearMonth.now(KOREA)
        val monthStart = thisMonth.atDay(1).atStartOfDay(KOREA).toInstant()
        val firstMonthStart =
            thisMonth
                .minusMonths(5)
                .atDay(1)
                .atStartOfDay(KOREA)
                .toInstant()
        insertPin(createdAt = monthStart)
        insertPin(createdAt = monthStart.minusSeconds(1))
        insertPin(createdAt = firstMonthStart)
        insertPin(createdAt = firstMonthStart.minusSeconds(1))
        insertPin(authorId = other.id, state = "TAKEN", takenBy = user.id, endedAt = monthStart)

        summary().andExpect {
            jsonPath("$.placed") { value(4) }
            jsonPath("$.monthly[*].placed") { value(contains(1, 0, 0, 0, 1, 1)) }
            jsonPath("$.monthly[*].discovered") { value(contains(0, 0, 0, 0, 0, 1)) }
        }
    }

    @Test
    fun `자리와 아티스트는 놓고 가져온 횟수로 상위 셋을 뽑는다`() {
        val another = insertTrack("검정치마")
        repeat(3) { insertPin(spotName = "성수역") }
        repeat(2) { insertPin(spotName = "서울숲", track = another) }
        insertPin(authorId = other.id, spotName = "서울숲", state = "TAKEN", takenBy = user.id)
        insertPin(authorId = other.id, spotName = "서울숲", state = "TAKEN", takenBy = user.id)
        insertPin(spotName = "가로수길")
        insertPin(spotName = "뚝섬")

        summary().andExpect {
            jsonPath("$.spots") { value(4) }
            jsonPath("$.topSpots[*].name") { value(contains("서울숲", "성수역", "가로수길")) }
            jsonPath("$.topSpots[*].count") { value(contains(4, 3, 1)) }
            jsonPath("$.topArtists[*].name") { value(contains("wave to earth", "검정치마")) }
            jsonPath("$.topArtists[*].count") { value(contains(7, 2)) }
        }
    }

    @Test
    fun `지도에는 머무는 내 핀과 발견한 곳만 비율로 보인다`() {
        val staying = insertPin()
        val expired = insertPin(expiresAt = now.minusSeconds(1))
        val withdrawn = insertPin(state = "WITHDRAWN")
        val found = insertPin(authorId = other.id, state = "TAKEN", takenBy = user.id)
        val others = insertPin(authorId = other.id)
        transactionTemplate.executeWithoutResult {
            recordPlaced(pinId = staying, lat = 37.6, lng = 127.0)
            recordPlaced(pinId = expired, lat = 10.0, lng = 10.0)
            recordPlaced(pinId = withdrawn, lat = 10.0, lng = 10.0)
            recordPlaced(pinId = others, lat = 10.0, lng = 10.0, userId = other.id)
            journalPlaceService.recordFound(
                userId = user.id,
                pinId = found,
                trackId = trackId,
                spotName = "서울숲",
                lat = 37.5,
                lng = 127.1,
            )
        }
        val ids =
            jdbcTemplate.queryForList(
                "SELECT id FROM journal_place WHERE pin_id IN (?, ?) ORDER BY id",
                Long::class.java,
                staying,
                found,
            )

        map().andExpect {
            status { isOk() }
            content {
                json(
                    """
                    {
                      "spots": 1,
                      "placed": 3,
                      "discovered": 1,
                      "markers": [
                        { "id": "j-${ids[0]}", "kind": "staying", "x": 0.0, "y": 0.0, "track": null },
                        { "id": "j-${ids[1]}", "kind": "found", "x": 1.0, "y": 1.0, "track": null }
                      ]
                    }
                    """.trimIndent(),
                    JsonCompareMode.STRICT,
                )
            }
        }
    }

    @Test
    fun `놓기가 취소되면 지도 기록도 남지 않는다`() {
        val pinId = insertPin()

        transactionTemplate.executeWithoutResult { status ->
            recordPlaced(pinId = pinId, lat = 37.5, lng = 127.0)
            status.setRollbackOnly()
        }

        assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM journal_place", Int::class.java)).isZero()
        assertThatThrownBy { recordPlaced(pinId = pinId, lat = 37.5, lng = 127.0) }
            .isInstanceOf(IllegalTransactionStateException::class.java)
    }

    @Test
    fun `탈퇴한 사람은 401을 반환한다`() {
        jdbcTemplate.update("UPDATE app_user SET withdrawn_at = now() WHERE id = ?", user.id)

        summary().andExpect { status { isUnauthorized() } }
        map().andExpect { status { isUnauthorized() } }
    }

    @Test
    fun `토큰이 없으면 401을 반환한다`() {
        mvc.get("/journal/summary").andExpect { status { isUnauthorized() } }
        mvc.get("/journal/map").andExpect { status { isUnauthorized() } }
    }

    private fun saveUser(): AppUser =
        appUserRepository.save(
            AppUser(
                role = UserRole.USER,
                authProvider = SocialProvider.KAKAO,
                createdAt = Instant.now(),
            ),
        )

    private fun insertTrack(artist: String): Long =
        requireNotNull(
            jdbcTemplate.queryForObject(
                "INSERT INTO track (title, artist, created_at) VALUES ('제목', ?, now()) RETURNING id",
                Long::class.java,
                artist,
            ),
        )

    private fun insertPin(
        authorId: Long = user.id,
        track: Long = trackId,
        spotName: String = "서울숲",
        state: String = "ACTIVE",
        createdAt: Instant = now,
        protectedUntil: Instant = createdAt,
        expiresAt: Instant = now.plus(Duration.ofDays(7)),
        endedAt: Instant? = if (state == "ACTIVE") null else now,
        takenBy: Long? = null,
        seeded: Boolean = false,
    ): Long =
        requireNotNull(
            jdbcTemplate.queryForObject(
                """
                INSERT INTO pin (author_id, track_id, spot_name, state, created_at, protected_until, expires_at,
                                 ended_at, taken_by, seeded)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                RETURNING id
                """.trimIndent(),
                Long::class.java,
                authorId,
                track,
                spotName,
                state,
                createdAt.atOffset(ZoneOffset.UTC),
                protectedUntil.atOffset(ZoneOffset.UTC),
                expiresAt.atOffset(ZoneOffset.UTC),
                endedAt?.atOffset(ZoneOffset.UTC),
                takenBy,
                seeded,
            ),
        )

    private fun insertNote(
        pinId: Long,
        body: String,
        fontKey: String = "handwriting",
        hidden: Boolean = false,
    ) {
        jdbcTemplate.update(
            "INSERT INTO note (pin_id, body, font_key, hidden, written_at) VALUES (?, ?, ?, ?, now())",
            pinId,
            body,
            fontKey,
            hidden,
        )
    }

    private fun recordPlaced(
        pinId: Long,
        lat: Double,
        lng: Double,
        userId: Long = user.id,
    ) {
        journalPlaceService.recordPlaced(
            userId = userId,
            pinId = pinId,
            trackId = trackId,
            spotName = "서울숲",
            lat = lat,
            lng = lng,
        )
    }

    private fun summary(): ResultActionsDsl =
        mvc.get("/journal/summary") {
            header(HttpHeaders.AUTHORIZATION, "Bearer $accessToken")
        }

    private fun map(): ResultActionsDsl =
        mvc.get("/journal/map") {
            header(HttpHeaders.AUTHORIZATION, "Bearer $accessToken")
        }

    companion object {
        private val KOREA = ZoneId.of("Asia/Seoul")
    }
}
