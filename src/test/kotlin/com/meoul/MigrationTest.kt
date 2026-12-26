package com.meoul

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.annotation.Import
import org.springframework.jdbc.core.JdbcTemplate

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
}
