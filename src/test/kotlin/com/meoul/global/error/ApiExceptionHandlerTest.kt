package com.meoul.global.error

import org.junit.jupiter.api.Test
import org.springframework.http.MediaType
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.post
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RestController

class ApiExceptionHandlerTest {
    private val controller = TestController()
    private val mvc =
        MockMvcBuilders
            .standaloneSetup(controller)
            .setControllerAdvice(ApiExceptionHandler())
            .build()

    @Test
    fun `잘못된 요청은 400을 반환한다`() {
        verifyError(DomainException.BadRequest(), 400, "bad_request", "잘못된 요청이에요")
    }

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

    @Test
    fun `핀과 텍스트 및 자리 이름 오류는 각각의 코드와 422를 반환한다`() {
        verifyError(DomainException.PinClosing(), 422, "pin_closing", "지금은 들을 수만 있어요")
        verifyError(DomainException.PinOutOfRange(), 422, "pin_out_of_range", "핀에서 100m 이내로 이동해 주세요")
        verifyError(DomainException.LocationSuspicious(), 422, "location_suspicious", "위치가 비정상적으로 변경됐어요. 다시 시도해 주세요")
        verifyError(DomainException.TextBlocked(), 422, "text_blocked", "사용할 수 없는 내용이 포함되어 있어요")
        verifyError(DomainException.SpotTooFar(), 422, "spot_too_far", "현재 위치와 가까운 자리 이름을 입력해 주세요")
    }

    @Test
    fun `지원하지 않는 응답 형식은 공통 오류와 406을 반환한다`() {
        mvc.get("/test/json") { accept = MediaType.APPLICATION_XML }.andExpect {
            status { isEqualTo(406) }
            jsonPath("$.code") { value("not_acceptable") }
            jsonPath("$.message") { value("요청한 응답 형식을 지원하지 않아요") }
        }
    }

    @Test
    fun `지원하지 않는 요청 형식은 공통 오류와 415를 반환한다`() {
        mvc
            .post("/test/json") {
                contentType = MediaType.TEXT_PLAIN
                content = "test"
            }.andExpect {
                status { isEqualTo(415) }
                jsonPath("$.code") { value("unsupported_media_type") }
                jsonPath("$.message") { value("지원하지 않는 요청 형식이에요") }
            }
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

        @GetMapping("/test/json", produces = [MediaType.APPLICATION_JSON_VALUE])
        fun read(): String = "{}"

        @PostMapping("/test/json", consumes = [MediaType.APPLICATION_JSON_VALUE])
        fun write() = Unit

        @GetMapping("/test/error")
        fun fail(): String = throw failure
    }
}
