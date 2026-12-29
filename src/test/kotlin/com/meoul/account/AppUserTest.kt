package com.meoul.account

import com.meoul.global.error.DomainException
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import java.time.Instant
import kotlin.test.Test

class AppUserTest {
    private val user =
        AppUser(
            role = UserRole.USER,
            authProvider = SocialProvider.KAKAO,
            createdAt = Instant.now(),
        )

    @Test
    fun `닉네임은 2자부터 10자까지 한글과 영문, 숫자를 받는다`() {
        listOf("가은", "Meoul2026", "가나다라마바사아자차").forEach { nickname ->
            user.changeNickname(nickname)
            assertThat(user.nickname).isEqualTo(nickname)
        }
    }

    @Test
    fun `규칙에 맞지 않는 닉네임은 거절하고 앞의 값을 유지한다`() {
        user.changeNickname("가은")
        listOf(
            "",
            "가",
            "가나다라마바사아자차카",
            "가 은",
            "가은!",
            "ㅋㅋ",
            "가은\n",
            "가은😀",
        ).forEach { nickname ->
            assertThatThrownBy { user.changeNickname(nickname) }
                .isInstanceOf(DomainException.NicknameInvalid::class.java)
        }
        assertThat(user.nickname).isEqualTo("가은")
    }

    @Test
    fun `출생연도는 올해 기준 만 14세부터 99세까지 받는다`() {
        listOf(2012, 1927).forEach { birthYear ->
            user.changeDemographics(
                birthYear = birthYear,
                gender = null,
                currentYear = 2026,
            )
            assertThat(user.birthYear).isEqualTo(birthYear)
        }
        listOf(2013, 1926).forEach { birthYear ->
            assertThatThrownBy {
                user.changeDemographics(
                    birthYear = birthYear,
                    gender = null,
                    currentYear = 2026,
                )
            }.isInstanceOf(DomainException.BirthYearInvalid::class.java)
        }
    }
}
