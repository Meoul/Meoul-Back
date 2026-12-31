package com.meoul.global.error

import org.springframework.http.HttpHeaders
import org.springframework.http.HttpStatusCode
import org.springframework.http.MediaType
import org.springframework.http.ResponseEntity
import org.springframework.security.access.AccessDeniedException
import org.springframework.security.core.AuthenticationException
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice
import org.springframework.web.context.request.WebRequest
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler

@RestControllerAdvice
class ApiExceptionHandler : ResponseEntityExceptionHandler() {
    @ExceptionHandler(DomainException::class)
    fun handle(e: DomainException): ResponseEntity<ErrorResponse> =
        ResponseEntity
            .status(statusOf(e))
            .body(ErrorResponse(code = e.code, message = e.message))

    @ExceptionHandler(AuthenticationException::class)
    fun handleAuthentication(e: AuthenticationException): ResponseEntity<ErrorResponse> =
        ResponseEntity
            .status(401)
            .contentType(MediaType.APPLICATION_JSON)
            .body(ErrorResponse("unauthorized", "로그인이 필요해요"))

    @ExceptionHandler(AccessDeniedException::class)
    fun handleAccessDenied(e: AccessDeniedException): ResponseEntity<ErrorResponse> =
        ResponseEntity
            .status(403)
            .contentType(MediaType.APPLICATION_JSON)
            .body(ErrorResponse("forbidden", "접근 권한이 없어요"))

    private fun statusOf(e: DomainException): Int =
        when (e) {
            is DomainException.BadRequest -> 400

            is DomainException.PinTaken -> 409

            is DomainException.Unauthorized,
            is DomainException.SocialInvalid,
            -> 401

            is DomainException.WriteBanned -> 403

            is DomainException.GiftNotFound,
            is DomainException.RecapEmpty,
            -> 404

            is DomainException.TooManyRequests -> 429

            is DomainException.MusicUnavailable,
            is DomainException.StoreUnavailable,
            -> 503

            is DomainException.PinHeld,
            is DomainException.PinProtected,
            is DomainException.PinClosing,
            is DomainException.PinOutOfRange,
            is DomainException.LocationSuspicious,
            is DomainException.SpotOccupied,
            is DomainException.PocketFull,
            is DomainException.PocketMax,
            is DomainException.DailyLimit,
            is DomainException.CandyShort,
            is DomainException.PriceChanged,
            is DomainException.OutOfSeason,
            is DomainException.NotYourTurn,
            is DomainException.AlreadyReplied,
            is DomainException.NoteTooLong,
            is DomainException.TextBlocked,
            is DomainException.SpotTooFar,
            is DomainException.AlreadyReported,
            is DomainException.GiftAlreadyClaimed,
            is DomainException.GiftExpired,
            is DomainException.ReceiptInvalid,
            is DomainException.PocketDuplicate,
            is DomainException.ThreadClosed,
            is DomainException.AlreadyBoosted,
            is DomainException.ConsentRequired,
            is DomainException.ConsentOutdated,
            is DomainException.NicknameInvalid,
            is DomainException.MembershipActive,
            is DomainException.BirthYearInvalid,
            -> 422
        }

    override fun createResponseEntity(
        body: Any?,
        headers: HttpHeaders,
        statusCode: HttpStatusCode,
        request: WebRequest,
    ): ResponseEntity<Any> {
        val error =
            when (statusCode.value()) {
                400 -> ErrorResponse("bad_request", "잘못된 요청이에요")
                401 -> ErrorResponse("unauthorized", "로그인이 필요해요")
                403 -> ErrorResponse("forbidden", "접근 권한이 없어요")
                404 -> ErrorResponse("not_found", "요청한 정보를 찾을 수 없어요")
                405 -> ErrorResponse("method_not_allowed", "지원하지 않는 요청 방식이에요")
                406 -> ErrorResponse("not_acceptable", "요청한 응답 형식을 지원하지 않아요")
                415 -> ErrorResponse("unsupported_media_type", "지원하지 않는 요청 형식이에요")
                else ->
                    if (statusCode.is5xxServerError) {
                        ErrorResponse("server_error", "서버 오류가 발생했어요")
                    } else {
                        ErrorResponse("bad_request", "잘못된 요청이에요")
                    }
            }

        val responseHeaders = HttpHeaders()
        responseHeaders.putAll(headers)
        responseHeaders.contentType = MediaType.APPLICATION_JSON
        return super.createResponseEntity(error, responseHeaders, statusCode, request)
    }

    @ExceptionHandler(Exception::class)
    fun handleUnexpectedException(e: Exception): ResponseEntity<ErrorResponse> {
        logger.error("Unexpected API error", e)

        return ResponseEntity
            .status(500)
            .body(ErrorResponse("server_error", "서버 오류가 발생했어요"))
    }
}
