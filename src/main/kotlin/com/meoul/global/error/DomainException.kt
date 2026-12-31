package com.meoul.global.error

sealed class DomainException(
    val code: String,
    override val message: String,
) : RuntimeException(message) {
    class BadRequest : DomainException("bad_request", "잘못된 요청이에요")

    class Unauthorized : DomainException("unauthorized", "로그인이 필요해요")

    class PinTaken : DomainException("pin_taken", "다른 사람이 먼저 가져갔어요")

    class PinHeld : DomainException("pin_held", "다른 사람이 이 핀을 잡고 있어요")

    class PinProtected : DomainException("pin_protected", "보호 중인 핀이에요")

    class PinClosing : DomainException("pin_closing", "지금은 들을 수만 있어요")

    class PinOutOfRange : DomainException("pin_out_of_range", "핀에서 100m 이내로 이동해 주세요")

    class LocationSuspicious : DomainException("location_suspicious", "위치가 비정상적으로 변경됐어요. 다시 시도해 주세요")

    class SpotOccupied : DomainException("spot_occupied", "이미 핀이 있는 자리예요")

    class PocketFull : DomainException("pocket_full", "보관함이 가득 찼어요")

    class PocketMax : DomainException("pocket_max", "보관함이 최대 크기예요")

    class DailyLimit : DomainException("daily_limit", "오늘 이용 횟수를 모두 사용했어요")

    class CandyShort(
        val short: Int,
    ) : DomainException("candy_short", "별사탕 ${short}개가 부족해요")

    class PriceChanged : DomainException("price_changed", "가격이 변경됐어요")

    class OutOfSeason : DomainException("out_of_season", "구매 가능한 계절이 아니에요")

    class NotYourTurn : DomainException("not_your_turn", "상대의 답장을 기다리는 중이에요")

    class AlreadyReplied : DomainException("already_replied", "이미 답장했어요")

    class NoteTooLong : DomainException("note_too_long", "쪽지 글자 수를 초과했어요")

    class TextBlocked : DomainException("text_blocked", "사용할 수 없는 내용이 포함되어 있어요")

    class SpotTooFar : DomainException("spot_too_far", "현재 위치와 가까운 자리 이름을 입력해 주세요")

    class WriteBanned(
        val remainingDays: Int,
    ) : DomainException("write_banned", "쪽지 작성 정지가 ${remainingDays}일 남았어요")

    class AlreadyReported : DomainException("already_reported", "이미 신고한 쪽지예요")

    class GiftNotFound : DomainException("notFound", "선물을 찾을 수 없어요")

    class GiftAlreadyClaimed : DomainException("alreadyClaimed", "이미 받은 선물이에요")

    class GiftExpired : DomainException("expired", "선물의 유효기간이 지났어요")

    class ReceiptInvalid : DomainException("receipt_invalid", "유효하지 않은 영수증이에요")

    class PocketDuplicate : DomainException("pocket_duplicate", "이미 보관함에 있는 곡이에요")

    class ThreadClosed : DomainException("thread_closed", "더 이상 답장을 보낼 수 없어요")

    class AlreadyBoosted : DomainException("already_boosted", "이미 적용된 기능이에요")

    class RecapEmpty : DomainException("recap_empty", "해당 연도의 기록이 없어요")

    class MusicUnavailable : DomainException("music_unavailable", "음악 검색을 이용할 수 없어요")

    class ConsentRequired : DomainException("consent_required", "약관 동의가 필요해요")

    class ConsentOutdated : DomainException("consent_outdated", "최신 약관에 동의해 주세요")

    class SocialInvalid : DomainException("social_invalid", "소셜 인증에 실패했어요")

    class NicknameInvalid : DomainException("nickname_invalid", "유효하지 않은 닉네임이에요")

    class MembershipActive : DomainException("membership_active", "멤버십 이용 중이에요")

    class StoreUnavailable : DomainException("store_unavailable", "결제 검증을 이용할 수 없어요")

    class TooManyRequests : DomainException("too_many_requests", "요청이 너무 많아요")

    class BirthYearInvalid : DomainException("birth_year_invalid", "유효하지 않은 출생연도예요")
}
