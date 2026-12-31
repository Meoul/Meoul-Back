package com.meoul.activity

// 문구를 한곳에서만 만들고 사람 정보가 섞이지 않게, 생성자를 막고 종류별 함수만 연다.
class NotificationContent private constructor(
    val kind: NotificationKind,
    val title: String,
    body: String,
    val trackId: Long? = null,
    val noteReadId: Long? = null,
    val pinId: Long? = null,
) {
    val body: String = body.takeCodePoints(MAX_BODY_LENGTH)

    companion object {
        private const val MAX_BODY_LENGTH = 120

        fun taken(
            spotName: String,
            trackTitle: String,
            trackId: Long,
        ): NotificationContent =
            NotificationContent(
                kind = NotificationKind.TAKEN,
                title = "누군가 당신의 노래를 가져갔어요",
                body =
                    spotAndTrack(
                        spotName = spotName,
                        trackTitle = trackTitle,
                    ),
                trackId = trackId,
            )

        fun continued(
            spotName: String,
            trackTitle: String,
            trackId: Long,
            hasNote: Boolean,
        ): NotificationContent =
            NotificationContent(
                kind = NotificationKind.CONTINUED,
                title = "당신이 머문 자리에 새 ${if (hasNote) "쪽지가" else "노래가"} 이어졌어요",
                body =
                    spotAndTrack(
                        spotName = spotName,
                        trackTitle =
                        trackTitle,
                    ),
                trackId = trackId,
            )

        fun protectionEnded(
            spotName: String,
            trackTitle: String,
            trackId: Long,
            pinId: Long,
        ): NotificationContent =
            NotificationContent(
                kind = NotificationKind.PROTECTION_ENDED,
                title = "보호 기간이 끝났어요",
                body =
                    spotAndTrack(
                        spotName = spotName,
                        trackTitle =
                        trackTitle,
                    ),
                trackId = trackId,
                pinId = pinId,
            )

        fun milestone(
            spotName: String,
            trackTitle: String,
            trackId: Long,
            readerCount: Int,
        ): NotificationContent =
            NotificationContent(
                kind = NotificationKind.MILESTONE,
                title = "당신의 쪽지를 읽은 사람이 ${readerCount}명을 넘었어요",
                body =
                    spotAndTrack(
                        spotName = spotName,
                        trackTitle =
                        trackTitle,
                    ),
                trackId = trackId,
            )

        fun replied(
            spotName: String,
            trackTitle: String,
            trackId: Long,
            noteReadId: Long,
        ): NotificationContent =
            NotificationContent(
                kind = NotificationKind.REPLIED,
                title = "답장이 왔어요",
                body =
                    spotAndTrack(
                        spotName = spotName,
                        trackTitle =
                        trackTitle,
                    ),
                trackId = trackId,
                noteReadId = noteReadId,
            )

        fun returned(trackId: Long): NotificationContent =
            NotificationContent(
                kind = NotificationKind.RETURNED,
                title = "노래가 보관함으로 돌아왔어요",
                body = "다른 자리에 놓아보세요",
                trackId = trackId,
            )

        fun gifted(amount: Int): NotificationContent =
            NotificationContent(
                kind = NotificationKind.GIFTED,
                title = "별사탕 선물이 왔어요",
                body = "${amount}개",
            )

        fun firstFound(
            spotName: String,
            trackTitle: String,
            trackId: Long,
        ): NotificationContent =
            NotificationContent(
                kind = NotificationKind.FIRST_FOUND,
                title = "이 동네 첫 노래를 누군가 발견했어요",
                body =
                    spotAndTrack(
                        spotName = spotName,
                        trackTitle =
                        trackTitle,
                    ),
                trackId = trackId,
            )

        private fun spotAndTrack(
            spotName: String,
            trackTitle: String,
        ): String = "$spotName · $trackTitle"

        // 곡 제목은 300자까지라 칸을 넘을 수 있다. 이모지가 반으로 잘리지 않게 코드 포인트로 센다.
        private fun String.takeCodePoints(max: Int): String =
            if (codePointCount(0, length) <= max) {
                this
            } else {
                substring(
                    0,
                    offsetByCodePoints(0, max - 1),
                ) + "…"
            }
    }
}
