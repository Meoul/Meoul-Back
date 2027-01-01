package com.meoul.global.security

import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import kotlin.test.Test

class HmacHasherTest {
    @Test
    fun `같은 비밀값이면 같은 해시, 다른 비밀값이면 다른 해시가 나온다`() {
        val hash = hasher("a").hash("KAKAO:123456789")

        assertThat(hash).matches("[0-9a-f]{64}")
        assertThat(hasher("a").hash("KAKAO:123456789")).isEqualTo(hash)
        assertThat(hasher("b").hash("KAKAO:123456789")).isNotEqualTo(hash)
        assertThat(RandomToken.hash("KAKAO:123456789")).isNotEqualTo(hash)
    }

    @Test
    fun `비밀값이 32바이트보다 짧으면 만들지 않는다`() {
        assertThatThrownBy { HandleProperties("short") }.isInstanceOf(IllegalArgumentException::class.java)
    }

    private fun hasher(letter: String): HmacHasher = HmacHasher(HandleProperties(letter.repeat(32)))
}
