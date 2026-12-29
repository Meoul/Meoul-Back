package com.meoul.account

import com.meoul.global.error.DomainException
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import java.time.Instant
import kotlin.test.Test

class ConsentTest {
    private val now = Instant.parse("2026-12-29T00:00:00Z")

    @Test
    fun `현재 약관 버전에 동의한다`() {
        val consent =
            Consent.agree(
                userId = 1,
                version =
                    Consent.CURRENT_VERSION,
                now = now,
            )
        assertThat(consent.version).isEqualTo(Consent.CURRENT_VERSION)
        assertThat(consent.agreedAt).isEqualTo(now)
    }

    @Test
    fun `현재 버전이 아니면 동의할 수 없다`() {
        listOf(
            Consent.CURRENT_VERSION - 1,
            Consent.CURRENT_VERSION +
                1,
        ).forEach { version ->
            assertThatThrownBy {
                Consent.agree(
                    userId = 1,
                    version = version,
                    now = now,
                )
            }.isInstanceOf(DomainException.ConsentOutdated::class.java)
        }
    }
}
