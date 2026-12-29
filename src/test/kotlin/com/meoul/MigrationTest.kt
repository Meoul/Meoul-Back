package com.meoul

import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.annotation.Import
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.transaction.annotation.Transactional

@SpringBootTest
@Import(TestcontainersConfiguration::class)
class MigrationTest(
    @Autowired private val jdbcTemplate: JdbcTemplate,
) {
    @Test
    fun `마이그레이션이 계정 테이블을 만든다`() {
        val tables =
            jdbcTemplate.queryForList(
                "SELECT table_name FROM information_schema.tables WHERE table_schema = 'public'",
                String::class.java,
            )

        assertThat(tables).contains(
            "app_user",
            "social_account",
            "suspended_identity",
            "refresh_token",
            "consent",
            "notification_setting",
        )
    }

    @Test
    fun `마이그레이션이 핀과 보관함 테이블을 만든다`() {
        val tables =
            jdbcTemplate.queryForList(
                "SELECT table_name FROM information_schema.tables WHERE table_schema = 'public'",
                String::class.java,
            )

        assertThat(tables).contains("pin", "note", "pocket_item", "daily_action_counter")
    }

    @Test
    @Transactional
    fun `같은 곡을 보관함에 두 번 담을 수 없다`() {
        val userId = insertUser()
        val trackId = insertTrack()
        insertPocketItem(userId = userId, trackId = trackId)

        assertThatThrownBy { insertPocketItem(userId = userId, trackId = trackId) }
            .isInstanceOf(DataIntegrityViolationException::class.java)
            .hasMessageContaining("pocket_item_user_id_track_id_key")
    }

    @Test
    @Transactional
    fun `핀 하나에 쪽지를 두 개 붙일 수 없다`() {
        val pinId = insertPin(trackId = insertTrack(), state = "ACTIVE")
        insertNote(pinId)

        assertThatThrownBy { insertNote(pinId) }
            .isInstanceOf(DataIntegrityViolationException::class.java)
            .hasMessageContaining("note_pin_id_key")
    }

    @Test
    @Transactional
    fun `핀 상태에 정해진 값만 들어간다`() {
        val trackId = insertTrack()

        assertThatThrownBy { insertPin(trackId = trackId, state = "EXPIRED") }
            .isInstanceOf(DataIntegrityViolationException::class.java)
            .hasMessageContaining("pin_state_check")
    }

    private fun insertUser(): Long =
        insertReturningId(
            "INSERT INTO app_user (role, auth_provider, created_at) VALUES ('USER', 'KAKAO', now()) RETURNING id",
        )

    private fun insertTrack(): Long =
        insertReturningId(
            "INSERT INTO track (title, artist, created_at) VALUES ('제목', '가수', now()) RETURNING id",
        )

    private fun insertPin(
        trackId: Long,
        state: String,
    ): Long =
        insertReturningId(
            """
            INSERT INTO pin (track_id, spot_name, state, protected_until, expires_at, created_at)
            VALUES (?, '자리', ?, now(), now(), now())
            RETURNING id
            """.trimIndent(),
            trackId,
            state,
        )

    private fun insertNote(pinId: Long) {
        jdbcTemplate.update("INSERT INTO note (pin_id, written_at) VALUES (?, now())", pinId)
    }

    private fun insertPocketItem(
        userId: Long,
        trackId: Long,
    ) {
        jdbcTemplate.update(
            "INSERT INTO pocket_item (user_id, track_id, source, acquired_at) VALUES (?, ?, 'SEARCH', now())",
            userId,
            trackId,
        )
    }

    private fun insertReturningId(
        sql: String,
        vararg args: Any,
    ): Long = requireNotNull(jdbcTemplate.queryForObject(sql, Long::class.java, *args))
}
