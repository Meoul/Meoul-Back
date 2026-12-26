package com.meoul.global.error

import org.junit.jupiter.api.Test
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RestController

class ApiExceptionHandlerTest {
    private val controller = TestController()
    private val mvc =
        MockMvcBuilders
            .standaloneSetup(controller)
            .setControllerAdvice(ApiExceptionHandler())
            .build()

    @Test
    fun `이미 가져간 핀은 409를 반환한다`() {
        verifyError(DomainException.PinTaken(), 409, "pin_taken", "다른 사람이 먼저 가져갔어요")
    }

    @Test
    fun `별사탕이 부족하면 422와 부족한 수량을 반환한다`() {
        verifyError(DomainException.CandyShort(2), 422, "candy_short", "별사탕 2개가 부족해요")
    }

    @Test
    fun `쪽지 작성 정지 시 403과 남은 일수를 반환한다`() {
        verifyError(DomainException.WriteBanned(3), 403, "write_banned", "쪽지 작성 정지가 3일 남았어요")
    }

    @Test
    fun `출생연도가 유효하지 않으면 422를 반환한다`() {
        verifyError(DomainException.BirthYearInvalid(), 422, "birth_year_invalid", "유효하지 않은 출생연도예요")
    }

    @Test
    fun `예상하지 못한 오류는 내부 내용을 숨기고 500을 반환한다`() {
        verifyError(IllegalStateException("internal"), 500, "server_error", "서버 오류가 발생했어요")
    }

    private fun verifyError(
        exception: RuntimeException,
        expectedStatus: Int,
        code: String,
        message: String,
    ) {
        controller.failure = exception
        mvc.get("/test/error").andExpect {
            status { isEqualTo(expectedStatus) }
            jsonPath("$.code") { value(code) }
            jsonPath("$.message") { value(message) }
        }
    }

    @RestController
    class TestController {
        lateinit var failure: RuntimeException

        @GetMapping("/test/error")
        fun fail(): String = throw failure
    }
}
