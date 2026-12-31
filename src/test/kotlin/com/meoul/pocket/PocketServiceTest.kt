package com.meoul.pocket

import com.meoul.TestcontainersConfiguration
import com.meoul.global.error.DomainException
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.context.annotation.Import
import org.springframework.jdbc.core.JdbcTemplate
import java.sql.Timestamp
import java.time.Instant
import java.util.concurrent.Callable
import java.util.concurrent.CyclicBarrier
import java.util.concurrent.Executors
import kotlin.test.Test

// 커밋과 롤백을 그대로 확인해야 해서 테스트에 @Transactional을 걸지 않는다.
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration::class)
class PocketServiceTest(
    @Autowired private val pocketService: PocketService,
    @Autowired private val pocketItemRepository: PocketItemRepository,
    @Autowired private val jdbcTemplate: JdbcTemplate,
) {
    private var userId: Long = 0

    @BeforeEach
    fun setUp() {
        userId = insertUser(capacity = 3)
    }

    @AfterEach
    fun tearDown() {
        pocketItemRepository.deleteAll()
        jdbcTemplate.update("DELETE FROM track")
        jdbcTemplate.update("DELETE FROM app_user")
    }

    @Test
    fun `칸이 남으면 검색한 곡을 담고 자리와 꾸미기는 비워 둔다`() {
        val trackId = insertTrack()

        pocketService.add(userId = userId, trackId = trackId)

        val item = pocketItemRepository.findAll().single()
        assertThat(item.userId).isEqualTo(userId)
        assertThat(item.trackId).isEqualTo(trackId)
        assertThat(item.source).isEqualTo(PocketSource.SEARCH)
        assertThat(item.waitingReason).isNull()
        assertThat(item.spotName).isNull()
        assertThat(item.skinKey).isNull()
        assertThat(item.particleKey).isNull()
    }

    @Test
    fun `칸이 꽉 차면 담을 수 없다`() {
        repeat(3) { pocketService.add(userId = userId, trackId = insertTrack()) }
        val before = snapshot(userId)

        assertThatThrownBy { pocketService.add(userId = userId, trackId = insertTrack()) }
            .isInstanceOf(DomainException.PocketFull::class.java)
        assertThat(snapshot(userId)).isEqualTo(before)
    }

    @Test
    fun `이미 있는 곡은 칸이 꽉 찼어도 중복으로 알려 준다`() {
        val trackIds = List(3) { insertTrack() }
        trackIds.forEach { pocketService.add(userId = userId, trackId = it) }

        assertThatThrownBy { pocketService.add(userId = userId, trackId = trackIds.first()) }
            .isInstanceOf(DomainException.PocketDuplicate::class.java)
    }

    @Test
    fun `기다리는 노래와 같은 곡도 담을 수 없다`() {
        val waitingId = saveWaiting(userId)

        assertThatThrownBy { pocketService.add(userId = userId, trackId = waitingId) }
            .isInstanceOf(DomainException.PocketDuplicate::class.java)
    }

    @Test
    fun `기다리는 노래는 칸 수에 들어가지 않는다`() {
        repeat(3) { saveWaiting(userId) }

        repeat(3) { pocketService.add(userId = userId, trackId = insertTrack()) }

        assertThat(pocketItemRepository.countByUserIdAndWaitingReasonIsNull(userId)).isEqualTo(3)
    }

    @Test
    fun `탈퇴했거나 없는 회원은 담을 수 없다`() {
        jdbcTemplate.update("UPDATE app_user SET withdrawn_at = now() WHERE id = ?", userId)
        val trackId = insertTrack()

        listOf(userId, -1L).forEach { id ->
            assertThatThrownBy { pocketService.add(userId = id, trackId = trackId) }
                .isInstanceOf(DomainException.Unauthorized::class.java)
        }
    }

    @Test
    fun `보관함의 곡을 비우고 기다리던 노래를 들인다`() {
        val dropId = insertTrack()
        val stayId = insertTrack()
        listOf(dropId, stayId).forEach { pocketService.add(userId = userId, trackId = it) }
        val waitingId = saveWaiting(userId)
        val acquiredAtBefore = findAcquiredAt(userId = userId, trackId = waitingId)

        pocketService.keepWaiting(userId = userId, trackId = waitingId, dropTrackId = dropId)

        assertThat(snapshot(userId)).isEqualTo(mapOf(stayId to null, waitingId to null))
        assertThat(findAcquiredAt(userId = userId, trackId = waitingId)).isEqualTo(acquiredAtBefore)
    }

    @Test
    fun `비울 곡이나 들일 노래가 맞지 않으면 아무것도 바꾸지 않는다`() {
        val pocketId = insertTrack()
        val otherPocketId = insertTrack()
        listOf(pocketId, otherPocketId).forEach { pocketService.add(userId = userId, trackId = it) }
        val waitingId = saveWaiting(userId)
        val otherWaitingId = saveWaiting(userId)
        val unknownId = insertTrack()
        val before = snapshot(userId)

        listOf(
            waitingId to unknownId,
            waitingId to otherWaitingId,
            waitingId to waitingId,
            unknownId to pocketId,
            otherPocketId to pocketId,
            pocketId to pocketId,
        ).forEach { (trackId, dropTrackId) ->
            assertThatThrownBy {
                pocketService.keepWaiting(userId = userId, trackId = trackId, dropTrackId = dropTrackId)
            }.isInstanceOf(DomainException.BadRequest::class.java)
            assertThat(snapshot(userId)).isEqualTo(before)
        }
    }

    @Test
    fun `기다리는 노래를 놓아 보낸다`() {
        val waitingId = saveWaiting(userId)
        val otherWaitingId = saveWaiting(userId)

        pocketService.releaseWaiting(userId = userId, trackId = waitingId)

        assertThat(snapshot(userId).keys).containsExactly(otherWaitingId)
    }

    @Test
    fun `놓아 보내기로는 보관함 안의 노래가 지워지지 않는다`() {
        val pocketId = insertTrack()
        pocketService.add(userId = userId, trackId = pocketId)

        pocketService.releaseWaiting(userId = userId, trackId = pocketId)
        pocketService.releaseWaiting(userId = userId, trackId = insertTrack())

        assertThat(snapshot(userId)).isEqualTo(mapOf(pocketId to null))
    }

    @Test
    fun `다른 사용자의 보관함에는 영향이 없다`() {
        val otherUserId = insertUser(capacity = 3)
        val pocketId = insertTrack()
        listOf(userId, otherUserId).forEach { pocketService.add(userId = it, trackId = pocketId) }
        val waitingId = saveWaiting(userId)
        saveWaiting(otherUserId, trackId = waitingId)
        val othersWaitingId = saveWaiting(otherUserId)
        val before = snapshot(otherUserId)

        assertThatThrownBy {
            pocketService.keepWaiting(userId = userId, trackId = othersWaitingId, dropTrackId = pocketId)
        }.isInstanceOf(DomainException.BadRequest::class.java)
        pocketService.releaseWaiting(userId = userId, trackId = othersWaitingId)
        pocketService.keepWaiting(userId = userId, trackId = waitingId, dropTrackId = pocketId)

        assertThat(snapshot(userId)).isEqualTo(mapOf(waitingId to null))
        assertThat(snapshot(otherUserId)).isEqualTo(before)
    }

    @Test
    fun `빈 칸이 하나일 때 두 곡을 동시에 담으면 하나만 성공한다`() {
        Executors.newFixedThreadPool(2).use { executor ->
            // 실행 순서가 매번 달라 여러 번 반복한다.
            repeat(20) {
                val racer = insertUser(capacity = 3)
                repeat(2) { pocketService.add(userId = racer, trackId = insertTrack()) }
                val barrier = CyclicBarrier(2)
                val attempts =
                    List(2) { insertTrack() }.map { trackId ->
                        Callable {
                            barrier.await()
                            runCatching { pocketService.add(userId = racer, trackId = trackId) }
                        }
                    }

                val results = executor.invokeAll(attempts).map { it.get() }

                assertThat(results.count { it.isSuccess }).isEqualTo(1)
                assertThat(results.mapNotNull { it.exceptionOrNull() })
                    .singleElement()
                    .isInstanceOf(DomainException.PocketFull::class.java)
                assertThat(snapshot(racer)).hasSize(3)
            }
        }
    }

    private fun snapshot(userId: Long): Map<Long, WaitingReason?> =
        pocketItemRepository
            .findAll()
            .filter { it.userId == userId }
            .associate { it.trackId to it.waitingReason }

    private fun findAcquiredAt(
        userId: Long,
        trackId: Long,
    ): Timestamp =
        requireNotNull(
            jdbcTemplate.queryForObject(
                "SELECT acquired_at FROM pocket_item WHERE user_id = ? AND track_id = ?",
                Timestamp::class.java,
                userId,
                trackId,
            ),
        )

    private fun saveWaiting(
        userId: Long,
        trackId: Long = insertTrack(),
    ): Long =
        pocketItemRepository
            .save(
                PocketItem(
                    userId = userId,
                    trackId = trackId,
                    spotName = "성수역 3번 출구",
                    source = PocketSource.RETURNED,
                    waitingReason = WaitingReason.RETURNED,
                    acquiredAt = Instant.now(),
                    skinKey = "opal",
                    particleKey = "snow",
                ),
            ).trackId

    private fun insertUser(capacity: Int): Long =
        insertReturningId(
            """
            INSERT INTO app_user (role, auth_provider, pocket_capacity, created_at)
            VALUES ('USER', 'KAKAO', ?, now())
            RETURNING id
            """.trimIndent(),
            capacity,
        )

    private fun insertTrack(): Long =
        insertReturningId("INSERT INTO track (title, artist, created_at) VALUES ('제목', '가수', now()) RETURNING id")

    private fun insertReturningId(
        sql: String,
        vararg args: Any,
    ): Long = requireNotNull(jdbcTemplate.queryForObject(sql, Long::class.java, *args))
}
